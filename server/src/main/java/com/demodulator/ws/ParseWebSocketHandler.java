package com.demodulator.ws;

import org.springframework.stereotype.Component;

/** /ws/parse：报文解析结果推送 */
@Component
public class ParseWebSocketHandler extends AbstractBroadcastHandler {

    @Override
    public String name() {
        return "parse";
    }
}
