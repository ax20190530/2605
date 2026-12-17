package com.demodulator.ws;

import org.springframework.stereotype.Component;

/** /ws/channel：通道控守实时数据推送（24 路通道帧计数 / 频偏快照） */
@Component
public class ChannelWebSocketHandler extends AbstractBroadcastHandler {

    @Override
    public String name() {
        return "channel";
    }
}
