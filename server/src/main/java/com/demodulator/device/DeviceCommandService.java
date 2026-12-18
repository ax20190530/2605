package com.demodulator.device;

import com.demodulator.channel.Channel;
import com.demodulator.link.LinkRegistry;
import com.demodulator.log.LogService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 通道参数 TCP 下发：通道配置保存后，把控守通道号、AD通道号、中心频点（Hz）、符号速率、启用状态
 * 序列化为 JSON bytes，按 Socket 包结构（16 字节小端头 + 数据内容）在后台经 TCP 发送至设备。
 * 中心频点由库内 kHz 换算为 Hz 后下发且不下发单位字段；关闭通道时带关闭前参数、enable=false 下发。
 * 下发在独立线程执行，不阻塞保存接口；结果写入配置下发日志与链路状态。
 */
@Service
public class DeviceCommandService {

    private static final Logger log = LoggerFactory.getLogger(DeviceCommandService.class);

    private final DeviceTcpProperties properties;
    private final DeviceTcpClient tcpClient;
    private final ObjectMapper objectMapper;
    private final LogService logService;
    private final LinkRegistry linkRegistry;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "device-tcp-dispatch");
        t.setDaemon(true);
        return t;
    });

    public DeviceCommandService(DeviceTcpProperties properties, DeviceTcpClient tcpClient,
                                ObjectMapper objectMapper, LogService logService, LinkRegistry linkRegistry) {
        this.properties = properties;
        this.tcpClient = tcpClient;
        this.objectMapper = objectMapper;
        this.logService = logService;
        this.linkRegistry = linkRegistry;
    }

    /** 通道参数下发（异步）：enable=true，频点以 Hz 下发，不下发单位字段 */
    public void dispatchChannelConfig(Channel channel) {
        if (channel == null || channel.getFreq() == null) {
            return;
        }
        dispatch(channel, true);
    }

    /** 关闭通道下发（异步）：带关闭前参数，enable=false，频点以 Hz 下发，不下发单位字段 */
    public void dispatchChannelClose(Channel channel) {
        if (channel == null) {
            return;
        }
        asyncDispatch(channel, false);
    }

    /**
     * 同步下发通道指令：供“关闭通道”场景等待 TCP 下发结果后再决定是否清空通道。
     *
     * @return null 表示下发成功；否则返回失败原因
     */
    public String sendChannelCommand(Channel channel, boolean enable) {
        if (channel == null) {
            return "通道不存在";
        }
        int ch = channel.getCh();
        String actionName = enable ? "参数" : "关闭通道";
        byte[] payload;
        try {
            Map<String, Object> body = buildBody(channel, enable);
            payload = objectMapper.writeValueAsBytes(body);
        } catch (Exception ex) {
            log.warn("通道 {} 下发报文序列化失败：{}", ch, ex.getMessage());
            return "下发报文序列化失败";
        }
        byte[] packet = TcpPacketBuilder.buildChannelControl(payload, System.currentTimeMillis() / 1000L);
        String packetHex = toHex(packet);
        String endpoint = properties.endpoint();
        linkRegistry.command("sending", "通道 " + ch + " " + actionName + "下发中");
        /* 后台日志（控制台/日志文件）保留完整下发报文，便于抓包比对；前端日志仅显示精简结果 */
        log.info("TCP 下发包 [通道 {}] → {}，{} 字节，hex={}", ch, endpoint, packet.length, packetHex);
        try {
            tcpClient.send(packet);
            String message = "通道 " + ch + " " + actionName + "下发成功（" + endpoint + "）";
            linkRegistry.command("ok", message);
            logService.record("配置下发", "INFO", message);
            return null;
        } catch (Exception ex) {
            String reason = ex.getMessage() == null || ex.getMessage().isEmpty()
                    ? ex.getClass().getSimpleName() : ex.getMessage();
            String message = "通道 " + ch + " " + actionName + "下发失败（" + endpoint + "）：" + reason;
            linkRegistry.command("error", message);
            logService.record("配置下发", "WARN", message);
            return reason;
        }
    }

    private void dispatch(Channel channel, boolean enable) {
        asyncDispatch(channel, enable);
    }

    private void asyncDispatch(Channel channel, boolean enable) {
        if (channel == null) {
            return;
        }
        executor.submit(() -> sendChannelCommand(channel, enable));
    }

    /** 组 JSON 字段：ch、rf、freq（库内 kHz 换算为 Hz）、symRate、enable；不下发单位字段 */
    static Map<String, Object> buildBody(Channel channel, boolean enable) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ch", channel.getCh());
        body.put("rf", parseRf(channel.getRf()));
        Long freq = channel.getFreq();
        body.put("freq", freq == null ? null : freq * 1000L);
        body.put("symRate", channel.getSRate());
        body.put("enable", enable);
        return body;
    }

    /** 报文转十六进制（大写、空格分隔），如 E8 4F F4 8E 40 00 00 00 ... */
    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 3);
        for (int i = 0; i < bytes.length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(String.format("%02X", bytes[i]));
        }
        return sb.toString();
    }

    private static Integer parseRf(String rf) {
        if (rf == null) {
            return null;
        }
        try {
            return Integer.valueOf(rf.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }
}
