package com.demodulator.ws;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/**
 * 原生 WebSocketHandler：维护会话集合并向所有在线客户端广播 JSON 字符串
 */
public abstract class AbstractBroadcastHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(AbstractBroadcastHandler.class);

    private final Set<WebSocketSession> sessions = new CopyOnWriteArraySet<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.add(session);
        log.info("[{}] 客户端接入：{}，当前连接数 {}", name(), session.getId(), sessions.size());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
        log.info("[{}] 客户端断开：{}，当前连接数 {}", name(), session.getId(), sessions.size());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        // 演示服务端仅做下行推送，收到上行消息时回显确认
        try {
            session.sendMessage(new TextMessage("{\"channel\":\"" + name() + "\",\"message\":\"received\"}"));
        } catch (IOException ex) {
            log.warn("[{}] 回写失败：{}", name(), ex.getMessage());
        }
    }

    public void broadcast(String json) {
        TextMessage message = new TextMessage(json);
        for (WebSocketSession session : sessions) {
            if (!session.isOpen()) {
                sessions.remove(session);
                continue;
            }
            try {
                synchronized (session) {
                    session.sendMessage(message);
                }
            } catch (IOException ex) {
                log.warn("[{}] 推送失败：{}", name(), ex.getMessage());
                sessions.remove(session);
            }
        }
    }

    public int online() {
        return sessions.size();
    }

    public abstract String name();
}
