package com.demodulator.channel;

import com.demodulator.common.BusinessException;
import com.demodulator.device.DeviceCommandService;
import com.demodulator.log.LogService;
import com.demodulator.recon.ReconSignal;
import com.demodulator.recon.ReconSignalRepository;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 通道控守：24 路通道列表、通道参数配置、关闭通道、实时通道数据、一键控守
 */
@Service
public class ChannelService {

    public static final int CHANNEL_TOTAL = 24;

    private final ChannelRepository channelRepository;
    private final ReconSignalRepository reconSignalRepository;
    private final LogService logService;
    private final DeviceCommandService deviceCommandService;

    public ChannelService(ChannelRepository channelRepository, ReconSignalRepository reconSignalRepository,
                          LogService logService, DeviceCommandService deviceCommandService) {
        this.channelRepository = channelRepository;
        this.reconSignalRepository = reconSignalRepository;
        this.logService = logService;
        this.deviceCommandService = deviceCommandService;
    }

    public static class ChannelUpdateRequest {
        public Integer rf;
        public Long freq;
        public Integer gain;
        public Long sRate;
        public String type;

        public ChannelUpdateRequest() {
        }

        public Integer rf() {
            return rf;
        }

        public Long freq() {
            return freq;
        }

        public Integer gain() {
            return gain;
        }

        public Long sRate() {
            return sRate;
        }

        public String type() {
            return type;
        }
    }

    public List<Channel> list() {
        return channelRepository.findAllByOrderByChAsc();
    }

    public Channel get(int ch) {
        return channelRepository.findById(ch)
                .orElseThrow(() -> new BusinessException("通道 " + ch + " 不存在"));
    }

    /** 通道参数更新：频点为空视为关闭/释放通道，带关闭前参数下发 enable=false */
    @Transactional
    public Channel update(int ch, ChannelUpdateRequest request) {
        Channel channel = get(ch);
        Long freq = request.freq();
        if (freq != null) {
            channel.setFreq(freq);
            Integer rf = request.rf();
            channel.setRf(rf == null ? channel.getRf() : String.valueOf(rf));
            channel.setGain(request.gain() == null ? 0 : request.gain());
            channel.setSRate(request.sRate());
            if (request.type() != null && !request.type().trim().isEmpty()) {
                channel.setType(request.type().trim());
            }
            String carrier = matchCarrier(channel.getRf());
            channel.setBitRate(request.sRate() == null ? null : request.sRate() * bitsPerSymbol(carrier));
            fillQuality(channel);
        } else {
            if (channel.getFreq() != null) {
                /* 频点清空即关闭通道：同步下发 enable=false，仅 TCP 下发成功才允许清空通道 */
                String error = deviceCommandService.sendChannelCommand(channel, false);
                if (error != null) {
                    throw new BusinessException("通道 " + ch + " 关闭通道下发失败：" + error);
                }
            }
            reset(channel);
        }
        Channel saved = channelRepository.save(channel);
        if (freq == null) {
            logService.record("通道配置", "INFO", "通道 " + ch + " 参数已更新：频点 空，增益 "
                    + saved.getGain() + " dB");
            logService.record("通道配置", "INFO", "通道 " + ch + " 已关闭，释放相关资源");
        } else {
            logService.record("通道配置", "INFO", "通道 " + ch + " 参数已更新：频点 " + freq + " kHz，增益 "
                    + saved.getGain() + " dB");
            /* 通道参数已保存：按协议组包并经 TCP 下发至设备（异步，不阻塞接口） */
            deviceCommandService.dispatchChannelConfig(saved);
        }
        return saved;
    }

    @Transactional
    public Channel close(int ch) {
        Channel channel = get(ch);
        if (channel.getFreq() == null) {
            throw new BusinessException("通道 " + ch + " 已处于空闲状态");
        }
        /* 关闭通道：同步下发 enable=false，仅 TCP 下发成功才清空通道；失败保持原配置 */
        String error = deviceCommandService.sendChannelCommand(channel, false);
        if (error != null) {
            throw new BusinessException("通道 " + ch + " 关闭通道下发失败：" + error);
        }
        reset(channel);
        Channel saved = channelRepository.save(channel);
        logService.record("通道配置", "INFO", "通道 " + ch + " 已关闭，释放相关资源");
        return saved;
    }

    /** 实时通道数据：模拟 TCP 通道数据帧到达，刷新帧计数与频偏 */
    @Transactional
    public List<Channel> tick() {
        List<Channel> channels = channelRepository.findAllByOrderByChAsc();
        for (Channel channel : channels) {
            if (channel.getFreq() == null) {
                continue;
            }
            long frames = channel.getFrames() == null ? 0 : channel.getFrames();
            channel.setFrames(frames + ThreadLocalRandom.current().nextInt(60, 380));
            int currentOffset = parseOffset(channel.getOffset());
            int nextOffset = Math.max(-200, Math.min(200, currentOffset + ThreadLocalRandom.current().nextInt(-3, 4)));
            channel.setOffset(String.valueOf(nextOffset));
        }
        return channelRepository.saveAll(channels);
    }

    /** 一键控守 / 红名单自动配置：把信号配置到首个空闲通道 */
    @Transactional
    public Channel assign(Long freq, Integer rf, Integer sym, String carrier) {
        Channel channel = channelRepository.findFirstByFreqIsNullOrderByChAsc()
                .orElseThrow(() -> new BusinessException("无空闲通道可配置"));
        channel.setFreq(freq);
        channel.setRf(rf == null ? channel.getRf() : String.valueOf(rf));
        long sRate = (sym == null ? 10L : sym) * 1000L;
        channel.setSRate(sRate);
        channel.setBitRate(sRate * bitsPerSymbol(carrier));
        channel.setGain(10);
        channel.setEmbed("是");
        channel.setTransec("否");
        channel.setDdc(true);
        channel.setDemod(false);
        channel.setDecode(false);
        fillQuality(channel);
        return channelRepository.save(channel);
    }

    public List<LogService.LogEntry> logs(int limit) {
        return logService.latestApi(limit);
    }

    public static int bitsPerSymbol(String carrier) {
        if (carrier == null) {
            return 2;
        }
        switch (carrier) {
            case "BPSK":
                return 1;
            case "QPSK":
                return 2;
            case "8PSK":
                return 3;
            case "16APSK":
            case "16QAM":
                return 4;
            default:
                return 2;
        }
    }

    /** 按射频通道号匹配自动侦察结果中的载波类型，用于计算码率 */
    private String matchCarrier(String rf) {
        if (rf == null || "-".equals(rf)) {
            return null;
        }
        try {
            int rfChannel = Integer.parseInt(rf.trim());
            return reconSignalRepository.findByRfOrderByIdAsc(rfChannel).stream()
                    .map(ReconSignal::getCarrier)
                    .filter(carrier -> carrier != null && !"未知".equals(carrier))
                    .findFirst()
                    .orElse(null);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private void fillQuality(Channel channel) {
        channel.setBer(String.format("%.1fe-7", ThreadLocalRandom.current().nextDouble(0.4, 3.4)));
        channel.setFer(String.format("%.1fe-6", ThreadLocalRandom.current().nextDouble(0.2, 2.2)));
        channel.setFrames(ThreadLocalRandom.current().nextLong(10000, 100000));
        channel.setCrc(String.format("%.2f%%", 99 + ThreadLocalRandom.current().nextDouble()));
        channel.setOffset(String.valueOf(ThreadLocalRandom.current().nextInt(-200, 201)));
    }

    private void reset(Channel channel) {
        channel.setFreq(null);
        channel.setSRate(null);
        channel.setBitRate(null);
        channel.setGain(0);
        channel.setBer("-");
        channel.setFer("-");
        channel.setFrames(0L);
        channel.setCrc("-");
        channel.setOffset("-");
        channel.setRf("-");
        channel.setEmbed("否");
        channel.setTransec("否");
        channel.setReserved("-");
        channel.setDemod(false);
        channel.setDecode(false);
        channel.setDdc(false);
        channel.setCarrier(null);
        channel.setSpec(null);
        channel.setFrame(null);
        channel.setSnr(null);
        channel.setLevel(null);
    }

    private int parseOffset(String offset) {
        if (offset == null || "-".equals(offset)) {
            return 0;
        }
        try {
            return Integer.parseInt(offset.replace("Hz", "").trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }
}
