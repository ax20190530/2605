package com.demodulator.ws;

import org.springframework.stereotype.Component;

/**
 * /ws/realtime：后台主动推送的实时业务数据通道。
 * 统一消息体：{channel:"realtime", topic:"channel|signals|packet|ops|links", data:...}
 */
@Component
public class RealtimeWebSocketHandler extends AbstractBroadcastHandler {

    @Override
    public String name() {
        return "realtime";
    }
}
