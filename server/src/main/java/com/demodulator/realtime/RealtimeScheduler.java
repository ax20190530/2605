package com.demodulator.realtime;

import com.demodulator.channel.Channel;
import com.demodulator.channel.ChannelService;
import com.demodulator.channel.Packet;
import com.demodulator.channel.PacketService;
import com.demodulator.link.LinkRegistry;
import com.demodulator.log.LogService;
import com.demodulator.ops.OpsService;
import com.demodulator.recon.ReconSignal;
import com.demodulator.recon.ReconSignalRepository;
import com.demodulator.ws.WsPushService;
import javax.annotation.PreDestroy;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 后台实时数据采集与 WebSocket 主动广播，每个业务模块走独立端点与独立信封。
 *
 * <p>推送节奏与原前端轮询/模拟节奏保持一致：
 * <ul>
 *   <li>频谱帧 100ms（/ws/spectrum，按启用通道推送 1025 点幅度曲线）</li>
 *   <li>通道实时快照 5s（/ws/channel）</li>
 *   <li>侦察信号状态演进 5s（/ws/signals，等待→识别中→已识别），仅在状态变化时广播全量</li>
 *   <li>出联信号通知 12s（api=false，经 /ws/recon-log 广播，与前端信号通知口径一致）</li>
 *   <li>新报文接收 18s（/ws/packet），900ms 后完成解析（解析结果经 /ws/parse 广播）</li>
 *   <li>硬件 / 软件状态 20s（/ws/ops）</li>
 *   <li>数据链路状态 10s（/ws/links）</li>
 * </ul>
 * 前端首屏仍走 HTTP 加载，之后以 WebSocket 推送增量刷新；将来接真实设备时，
 * 只需替换各 Service 的数据生产逻辑，推送通道与前端无需改动。
 */
@Component
public class RealtimeScheduler {

    private static final Logger log = LoggerFactory.getLogger(RealtimeScheduler.class);

    private final ChannelService channelService;
    private final ReconSignalRepository signalRepository;
    private final PacketService packetService;
    private final OpsService opsService;
    private final LinkRegistry linkRegistry;
    private final LogService logService;
    private final WsPushService wsPush;
    private final SpectrumFrameProducer spectrumFrameProducer;

    /** 报文两阶段处理中，延迟执行解析的独立守护线程，避免占用 Spring 调度线程 */
    private final ScheduledExecutorService parseDelayExecutor =
            Executors.newSingleThreadScheduledExecutor(runnable -> {
                Thread thread = new Thread(runnable, "realtime-packet-parse");
                thread.setDaemon(true);
                return thread;
            });

    public RealtimeScheduler(ChannelService channelService,
                             ReconSignalRepository signalRepository,
                             PacketService packetService,
                             OpsService opsService,
                             LinkRegistry linkRegistry,
                             LogService logService,
                             WsPushService wsPush,
                             SpectrumFrameProducer spectrumFrameProducer) {
        this.channelService = channelService;
        this.signalRepository = signalRepository;
        this.packetService = packetService;
        this.opsService = opsService;
        this.linkRegistry = linkRegistry;
        this.logService = logService;
        this.wsPush = wsPush;
        this.spectrumFrameProducer = spectrumFrameProducer;
    }

    /** 频谱帧：按启用通道生成幅度曲线并经 /ws/spectrum 广播，无连接时跳过计算 */
    @Scheduled(fixedDelay = 100L, initialDelay = 4_000L)
    public void pushSpectrum() {
        if (!wsPush.hasSpectrumClients()) {
            return;
        }
        try {
            List<SpectrumFrameProducer.SpectrumFrame> frames = spectrumFrameProducer.nextFrames();
            if (!frames.isEmpty()) {
                wsPush.pushSpectrum(frames);
            }
        } catch (Exception ex) {
            log.warn("频谱帧推送失败：{}", ex.getMessage());
        }
    }

    /** 通道实时快照：数据由设备 TCP 推送更新（ChannelTcpSnapshotListener），这里定期广播全量 24 路 */
    @Scheduled(fixedDelay = 5_000L, initialDelay = 2_000L)
    public void pushChannels() {
        try {
            List<Channel> channels = channelService.list();
            linkRegistry.touch("channel");
            wsPush.pushChannel(channels);
        } catch (Exception ex) {
            log.warn("通道实时推送失败：{}", ex.getMessage());
        }
    }

    /** 侦察信号状态自动演进：每次推进一条，变化后广播最新信号列表 */
    @Scheduled(fixedDelay = 5_000L, initialDelay = 6_000L)
    public void evolveSignals() {
        try {
            List<ReconSignal> all = signalRepository.findAllByOrderByIdAsc();
            List<ReconSignal> waiting = all.stream().filter(s -> "等待".equals(s.getStatus()))
                    .collect(Collectors.toList());
            List<ReconSignal> processing = all.stream().filter(s -> "识别中".equals(s.getStatus()))
                    .collect(Collectors.toList());

            ReconSignal target;
            boolean restartRound = false;
            if (!waiting.isEmpty()) {
                target = waiting.get(ThreadLocalRandom.current().nextInt(waiting.size()));
                target.setStatus("识别中");
            } else if (!processing.isEmpty()) {
                target = processing.get(ThreadLocalRandom.current().nextInt(processing.size()));
                target.setStatus("已识别");
            } else {
                // 全部到达“已识别”终态后开启新一轮侦察：随机一条回到“等待”，保证实时推送连续
                List<ReconSignal> done = all.stream().filter(s -> "已识别".equals(s.getStatus()))
                        .collect(Collectors.toList());
                if (done.isEmpty()) {
                    return;
                }
                target = done.get(ThreadLocalRandom.current().nextInt(done.size()));
                target.setStatus("等待");
                restartRound = true;
            }
            signalRepository.save(target);
            linkRegistry.touch("scout");
            if (wsPush.hasSignalsClients()) {
                wsPush.pushSignals(signalRepository.findAllByOrderByIdAsc());
            }
            if (restartRound) {
                log.debug("侦察信号全部识别完成，开启新一轮侦察");
            }
        } catch (Exception ex) {
            log.warn("侦察信号推送失败：{}", ex.getMessage());
        }
    }

    /** 周期性产生一条出联信号通知（写入系统日志并由 /ws/recon-log 实时推送） */
    @Scheduled(fixedDelay = 12_000L, initialDelay = 9_000L)
    public void pushSignalNotice() {
        try {
            List<ReconSignal> all = signalRepository.findAllByOrderByIdAsc();
            if (all.isEmpty()) {
                return;
            }
            ReconSignal signal = all.get(ThreadLocalRandom.current().nextInt(all.size()));
            logService.recordSystem("信号通知", "INFO",
                    "通道" + signal.getRf() + "，在 " + signal.getFreq() + " kHz 频点出现出联");
        } catch (Exception ex) {
            log.warn("出联通知推送失败：{}", ex.getMessage());
        }
    }

    /** 周期性接收一条新报文，延迟 900ms 模拟两阶段解析，解析完成由 /ws/parse 推送 */
    @Scheduled(fixedDelay = 18_000L, initialDelay = 5_000L)
    public void receivePacket() {
        try {
            Packet packet = packetService.receive(new PacketService.ReceiveRequest(null, null, null));
            Map<String, Object> tick = new LinkedHashMap<>();
            tick.put("id", packet.getId());
            tick.put("termId", packet.getTermId());
            wsPush.pushPacket(tick);

            parseDelayExecutor.schedule(() -> {
                try {
                    packetService.parse(packet.getId());
                } catch (Exception ex) {
                    // ESP 加密报文不可解析等业务异常已由日志/状态体现，这里仅兜底避免调度线程报错
                    log.debug("报文 {} 自动解析跳过：{}", packet.getId(), ex.getMessage());
                }
            }, 900L, TimeUnit.MILLISECONDS);
        } catch (Exception ex) {
            log.warn("实时报文接收失败：{}", ex.getMessage());
        }
    }

    /** 硬件分组与软件运行状态快照，经 /ws/ops 广播 */
    @Scheduled(fixedDelay = 20_000L, initialDelay = 12_000L)
    public void pushOps() {
        try {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("hardware", opsService.hardware());
            data.put("software", opsService.software());
            wsPush.pushOps(data);
        } catch (Exception ex) {
            log.warn("硬件软件状态推送失败：{}", ex.getMessage());
        }
    }

    /** 数据链路登记状态，经 /ws/links 广播 */
    @Scheduled(fixedDelay = 10_000L, initialDelay = 3_000L)
    public void pushLinks() {
        try {
            wsPush.pushLinks(linkRegistry.list());
        } catch (Exception ex) {
            log.warn("链路状态推送失败：{}", ex.getMessage());
        }
    }

    @PreDestroy
    public void shutdown() {
        parseDelayExecutor.shutdownNow();
    }
}
