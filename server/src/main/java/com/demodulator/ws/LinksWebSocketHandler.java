package com.demodulator.ws;

import org.springframework.stereotype.Component;

/** /ws/links：链路状态推送（数据链路登记状态列表） */
@Component
public class LinksWebSocketHandler extends AbstractBroadcastHandler {

    @Override
    public String name() {
        return "links";
    }
}
