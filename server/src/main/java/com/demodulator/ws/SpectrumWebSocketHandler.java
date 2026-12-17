package com.demodulator.ws;

import org.springframework.stereotype.Component;

/** /ws/spectrum：主界面频谱帧推送 */
@Component
public class SpectrumWebSocketHandler extends AbstractBroadcastHandler {

    @Override
    public String name() {
        return "spectrum";
    }
}
