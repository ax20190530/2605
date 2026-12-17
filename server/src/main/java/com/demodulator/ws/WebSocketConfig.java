package com.demodulator.ws;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * WebSocket 端点注册（每个业务模块独立端点、独立信封，便于维护与抓包查看）：
 * /ws/spectrum（频谱帧）、/ws/signals（自动侦察结果）、/ws/recon-log（自动侦察日志）、
 * /ws/parse（报文解析）、/ws/channel（通道控守）、/ws/packet（阅报查询）、
 * /ws/ops（运维运控）、/ws/links（链路状态）
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final ParseWebSocketHandler parseWebSocketHandler;
    private final SpectrumWebSocketHandler spectrumWebSocketHandler;
    private final SignalsWebSocketHandler signalsWebSocketHandler;
    private final ReconLogWebSocketHandler reconLogWebSocketHandler;
    private final ChannelWebSocketHandler channelWebSocketHandler;
    private final PacketWebSocketHandler packetWebSocketHandler;
    private final OpsWebSocketHandler opsWebSocketHandler;
    private final LinksWebSocketHandler linksWebSocketHandler;

    public WebSocketConfig(ParseWebSocketHandler parseWebSocketHandler,
                           SpectrumWebSocketHandler spectrumWebSocketHandler,
                           SignalsWebSocketHandler signalsWebSocketHandler,
                           ReconLogWebSocketHandler reconLogWebSocketHandler,
                           ChannelWebSocketHandler channelWebSocketHandler,
                           PacketWebSocketHandler packetWebSocketHandler,
                           OpsWebSocketHandler opsWebSocketHandler,
                           LinksWebSocketHandler linksWebSocketHandler) {
        this.parseWebSocketHandler = parseWebSocketHandler;
        this.spectrumWebSocketHandler = spectrumWebSocketHandler;
        this.signalsWebSocketHandler = signalsWebSocketHandler;
        this.reconLogWebSocketHandler = reconLogWebSocketHandler;
        this.channelWebSocketHandler = channelWebSocketHandler;
        this.packetWebSocketHandler = packetWebSocketHandler;
        this.opsWebSocketHandler = opsWebSocketHandler;
        this.linksWebSocketHandler = linksWebSocketHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(parseWebSocketHandler, "/ws/parse")
                .setAllowedOriginPatterns("*");
        registry.addHandler(spectrumWebSocketHandler, "/ws/spectrum")
                .setAllowedOriginPatterns("*");
        registry.addHandler(signalsWebSocketHandler, "/ws/signals")
                .setAllowedOriginPatterns("*");
        registry.addHandler(reconLogWebSocketHandler, "/ws/recon-log")
                .setAllowedOriginPatterns("*");
        registry.addHandler(channelWebSocketHandler, "/ws/channel")
                .setAllowedOriginPatterns("*");
        registry.addHandler(packetWebSocketHandler, "/ws/packet")
                .setAllowedOriginPatterns("*");
        registry.addHandler(opsWebSocketHandler, "/ws/ops")
                .setAllowedOriginPatterns("*");
        registry.addHandler(linksWebSocketHandler, "/ws/links")
                .setAllowedOriginPatterns("*");
    }
}
