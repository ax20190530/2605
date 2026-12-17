package com.demodulator.ws;

import org.springframework.stereotype.Component;

/** /ws/packet：阅报查询新报文通知推送（报文落库后通知前端刷新，解析结果另走 /ws/parse） */
@Component
public class PacketWebSocketHandler extends AbstractBroadcastHandler {

    @Override
    public String name() {
        return "packet";
    }
}
