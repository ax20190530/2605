package com.demodulator.ws;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * WebSocket 推送统一入口：REST 接口处理完成后调用内部 Service 方法推送。
 * 每个业务模块使用独立端点与独立信封（channel 与端点同名），不再走统一 realtime+topic 信封。
 */
@Component
public class WsPushService {

    private static final Logger log = LoggerFactory.getLogger(WsPushService.class);

    private final ObjectMapper objectMapper;
    private final ParseWebSocketHandler parseHandler;
    private final SpectrumWebSocketHandler spectrumHandler;
    private final SignalsWebSocketHandler signalsHandler;
    private final ReconLogWebSocketHandler reconLogHandler;
    private final ChannelWebSocketHandler channelHandler;
    private final PacketWebSocketHandler packetHandler;
    private final OpsWebSocketHandler opsHandler;
    private final LinksWebSocketHandler linksHandler;

    public WsPushService(ObjectMapper objectMapper,
                         ParseWebSocketHandler parseHandler,
                         SpectrumWebSocketHandler spectrumHandler,
                         SignalsWebSocketHandler signalsHandler,
                         ReconLogWebSocketHandler reconLogHandler,
                         ChannelWebSocketHandler channelHandler,
                         PacketWebSocketHandler packetHandler,
                         OpsWebSocketHandler opsHandler,
                         LinksWebSocketHandler linksHandler) {
        this.objectMapper = objectMapper;
        this.parseHandler = parseHandler;
        this.spectrumHandler = spectrumHandler;
        this.signalsHandler = signalsHandler;
        this.reconLogHandler = reconLogHandler;
        this.channelHandler = channelHandler;
        this.packetHandler = packetHandler;
        this.opsHandler = opsHandler;
        this.linksHandler = linksHandler;
    }

    public void pushParse(Map<String, Object> payload) {
        broadcast(parseHandler, payload, "parse");
    }

    /** 当前是否有 /ws/spectrum 在线客户端 */
    public boolean hasSpectrumClients() {
        return spectrumHandler.online() > 0;
    }

    /** 当前是否有 /ws/signals 在线客户端 */
    public boolean hasSignalsClients() {
        return signalsHandler.online() > 0;
    }

    /** 频谱帧推送：/ws/spectrum，信封 {channel:"spectrum", ts, data:[{rf,sequence,timestampMs,amplitudes}]} */
    public void pushSpectrum(Object frames) {
        broadcast(spectrumHandler, envelope("spectrum", frames), "spectrum");
    }

    /** 自动侦察结果推送：/ws/signals，信封 {channel:"signals", ts, data:[...]} */
    public void pushSignals(Object signals) {
        broadcast(signalsHandler, envelope("signals", signals), "signals");
    }

    /** 自动侦察日志推送：/ws/recon-log，信封 {channel:"reconLog", ts, data:{time,level,type,content,api}} */
    public void pushReconLog(String time, String level, String type, String content, boolean api) {
        Map<String, Object> logData = new LinkedHashMap<>();
        logData.put("time", time);
        logData.put("level", level);
        logData.put("type", type);
        logData.put("content", content);
        logData.put("api", api);
        broadcast(reconLogHandler, envelope("reconLog", logData), "reconLog");
    }

    /** 日志推送：经 /ws/recon-log 推送单条自动侦察日志 */
    public void pushLog(String time, String level, String type, String content, boolean api) {
        pushReconLog(time, level, type, content, api);
    }

    /** 通道控守实时快照：/ws/channel，信封 {channel:"channel", ts, data:[...24 路通道]} */
    public void pushChannel(Object channels) {
        broadcast(channelHandler, envelope("channel", channels), "channel");
    }

    /** 阅报查询新报文通知：/ws/packet，信封 {channel:"packet", ts, data:{id,termId}} */
    public void pushPacket(Object tick) {
        broadcast(packetHandler, envelope("packet", tick), "packet");
    }

    /** 运维运控状态快照：/ws/ops，信封 {channel:"ops", ts, data:{hardware,software}} */
    public void pushOps(Object data) {
        broadcast(opsHandler, envelope("ops", data), "ops");
    }

    /** 链路状态列表：/ws/links，信封 {channel:"links", ts, data:[...]} */
    public void pushLinks(Object links) {
        broadcast(linksHandler, envelope("links", links), "links");
    }

    private Map<String, Object> envelope(String channel, Object data) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("channel", channel);
        payload.put("ts", System.currentTimeMillis());
        payload.put("data", data);
        return payload;
    }

    private void broadcast(AbstractBroadcastHandler handler, Map<String, Object> payload, String channel) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            handler.broadcast(json);
        } catch (Exception ex) {
            log.warn("WebSocket[{}] 推送失败：{}", channel, ex.getMessage());
        }
    }
}
