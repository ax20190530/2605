package com.demodulator.ws;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * WebSocket 端点注册：/ws/audit（日志）、/ws/parse（报文解析）、/ws/realtime（后台主动推送的实时数据）
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final AuditWebSocketHandler auditWebSocketHandler;
    private final ParseWebSocketHandler parseWebSocketHandler;
    private final RealtimeWebSocketHandler realtimeWebSocketHandler;

    public WebSocketConfig(AuditWebSocketHandler auditWebSocketHandler,
                           ParseWebSocketHandler parseWebSocketHandler,
                           RealtimeWebSocketHandler realtimeWebSocketHandler) {
        this.auditWebSocketHandler = auditWebSocketHandler;
        this.parseWebSocketHandler = parseWebSocketHandler;
        this.realtimeWebSocketHandler = realtimeWebSocketHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(auditWebSocketHandler, "/ws/audit")
                .setAllowedOriginPatterns("*");
        registry.addHandler(parseWebSocketHandler, "/ws/parse")
                .setAllowedOriginPatterns("*");
        registry.addHandler(realtimeWebSocketHandler, "/ws/realtime")
                .setAllowedOriginPatterns("*");
    }
}
