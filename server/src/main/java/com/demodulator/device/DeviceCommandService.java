package com.demodulator.device;

import com.demodulator.channel.Channel;
import com.demodulator.link.LinkRegistry;
import com.demodulator.log.LogService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 通道参数 TCP 下发：通道配置保存后，把控守通道号、AD通道号、中心频点、符号速率
 * 序列化为 JSON bytes，按 Socket 包结构（16 字节小端头 + 数据内容）在后台经 TCP 发送至设备。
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

    /** 通道参数下发（异步）：频点为空（释放通道）时不下发 */
    public void dispatchChannelConfig(Channel channel) {
        if (channel == null || channel.getFreq() == null) {
            return;
        }
        int ch = channel.getCh();
        byte[] payload;
        String jsonText;
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("ch", channel.getCh());
            body.put("rf", parseRf(channel.getRf()));
            body.put("freq", channel.getFreq());
            body.put("freqUnit", "kHz");
            body.put("symRate", channel.getSRate());
            payload = objectMapper.writeValueAsBytes(body);
            jsonText = new String(payload, StandardCharsets.UTF_8);
        } catch (Exception ex) {
            log.warn("通道 {} 下发报文序列化失败：{}", ch, ex.getMessage());
            return;
        }
        byte[] packet = TcpPacketBuilder.buildChannelControl(payload, System.currentTimeMillis() / 1000L);
        String packetHex = toHex(packet);
        linkRegistry.command("sending", "通道 " + ch + " 参数下发中");
        executor.submit(() -> {
            String endpoint = properties.endpoint();
            String summary = "通道 " + ch + " 参数下发（类型 0x01 通道控守指令 / 格式 0x02 Json / CRC 0xAAAA / 数据长度 "
                    + payload.length + " / 包长 " + packet.length + "）→ " + endpoint + "，内容 " + jsonText
                    + "，报文 " + packetHex;
            /* 后台日志（控制台/日志文件）输出完整下发报文，便于抓包比对 */
            log.info("TCP 下发包 [通道 {}] → {}，{} 字节，hex={}", ch, endpoint, packet.length, packetHex);
            try {
                tcpClient.send(packet);
                String message = "通道 " + ch + " 参数已下发至 " + endpoint;
                linkRegistry.command("ok", message);
                logService.record("配置下发", "INFO", summary + " 成功");
            } catch (Exception ex) {
                String message = "通道 " + ch + " 参数下发失败（" + endpoint + "）：" + ex.getMessage();
                linkRegistry.command("error", message);
                logService.record("配置下发", "WARN", summary + " 失败：" + ex.getMessage());
            }
        });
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
