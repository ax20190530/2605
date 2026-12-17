package com.demodulator.ws;

import org.springframework.stereotype.Component;

/** /ws/ops：运维运控状态推送（硬件分组与软件运行状态快照） */
@Component
public class OpsWebSocketHandler extends AbstractBroadcastHandler {

    @Override
    public String name() {
        return "ops";
    }
}
