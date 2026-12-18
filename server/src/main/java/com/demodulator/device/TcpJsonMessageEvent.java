package com.demodulator.device;

/**
 * 设备 TCP 长连接收到完整 JSON 报文事件，由 ChannelTcpSnapshotListener 解析控守通道批量更新。
 */
public class TcpJsonMessageEvent {

    private final String payload;

    public TcpJsonMessageEvent(String payload) {
        this.payload = payload;
    }

    public String getPayload() {
        return payload;
    }
}
