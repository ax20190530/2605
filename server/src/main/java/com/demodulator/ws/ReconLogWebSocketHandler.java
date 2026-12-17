package com.demodulator.ws;

import org.springframework.stereotype.Component;

/** /ws/recon-log：主界面自动侦察日志推送 */
@Component
public class ReconLogWebSocketHandler extends AbstractBroadcastHandler {

    @Override
    public String name() {
        return "reconLog";
    }
}
