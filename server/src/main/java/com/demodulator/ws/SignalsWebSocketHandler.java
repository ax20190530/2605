package com.demodulator.ws;

import org.springframework.stereotype.Component;

/** /ws/signals：主界面自动侦察结果推送 */
@Component
public class SignalsWebSocketHandler extends AbstractBroadcastHandler {

    @Override
    public String name() {
        return "signals";
    }
}
