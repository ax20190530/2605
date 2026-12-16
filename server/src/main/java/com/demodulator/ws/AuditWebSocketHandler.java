package com.demodulator.ws;

import org.springframework.stereotype.Component;

/** /ws/audit：自动侦察日志 / 接口调用日志推送 */
@Component
public class AuditWebSocketHandler extends AbstractBroadcastHandler {

    @Override
    public String name() {
        return "audit";
    }
}
