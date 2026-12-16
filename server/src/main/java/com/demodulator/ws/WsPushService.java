package com.demodulator.ws;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * WebSocket 推送统一入口：REST 接口处理完成后调用内部 Service 方法推送
 */
@Component
public class WsPushService {

    private static final Logger log = LoggerFactory.getLogger(WsPushService.class);

    private final ObjectMapper objectMapper;
    private final AuditWebSocketHandler auditHandler;
    private final ParseWebSocketHandler parseHandler;
    private final RealtimeWebSocketHandler realtimeHandler;

    public WsPushService(ObjectMapper objectMapper,
                         AuditWebSocketHandler auditHandler,
                         ParseWebSocketHandler parseHandler,
                         RealtimeWebSocketHandler realtimeHandler) {
        this.objectMapper = objectMapper;
        this.auditHandler = auditHandler;
        this.parseHandler = parseHandler;
        this.realtimeHandler = realtimeHandler;
    }

    public void pushAudit(Map<String, Object> payload) {
        broadcast(auditHandler, payload, "audit");
    }

    public void pushParse(Map<String, Object> payload) {
        broadcast(parseHandler, payload, "parse");
    }

    /** 实时业务数据推送：/ws/realtime，按 topic 区分通道/侦察/报文/运维/链路 */
    public void pushRealtime(String topic, Object data) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("channel", "realtime");
        payload.put("topic", topic);
        payload.put("ts", System.currentTimeMillis());
        payload.put("data", data);
        broadcast(realtimeHandler, payload, "realtime-" + topic);
    }

    /** 日志推送：/ws/audit 单条日志 */
    public void pushLog(String time, String level, String type, String content, boolean api) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("channel", "audit");
        payload.put("time", time);
        payload.put("level", level);
        payload.put("type", type);
        payload.put("content", content);
        payload.put("api", api);
        pushAudit(payload);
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
