package com.demodulator.device;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import org.springframework.stereotype.Component;

/**
 * 设备 TCP 下发客户端：按 device.tcp 配置的地址建立短连接发送整包后关闭
 */
@Component
public class DeviceTcpClient {

    private final DeviceTcpProperties properties;

    public DeviceTcpClient(DeviceTcpProperties properties) {
        this.properties = properties;
    }

    public void send(byte[] packet) throws Exception {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(properties.getHost(), properties.getPort()),
                    properties.getConnectTimeoutMs());
            socket.setSoTimeout(properties.getReadTimeoutMs());
            OutputStream out = socket.getOutputStream();
            out.write(packet);
            out.flush();
        }
    }
}
