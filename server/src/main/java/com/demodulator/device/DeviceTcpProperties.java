package com.demodulator.device;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 设备 TCP 下发地址配置：application.yml 中 device.tcp.host / device.tcp.port 可自定义
 */
@Component
@ConfigurationProperties(prefix = "device.tcp")
public class DeviceTcpProperties {

    private String host = "10.10.20.31";
    private int port = 9104;
    private int connectTimeoutMs = 1500;
    private int readTimeoutMs = 1500;
    /** 长连接探活/重连周期（毫秒），默认 3000 */
    private int reconnectIntervalMs = 3000;

    public String getHost() {
        return host;
    }

    public void setHost(String host) {
        this.host = host;
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public int getConnectTimeoutMs() {
        return connectTimeoutMs;
    }

    public void setConnectTimeoutMs(int connectTimeoutMs) {
        this.connectTimeoutMs = connectTimeoutMs;
    }

    public int getReadTimeoutMs() {
        return readTimeoutMs;
    }

    public void setReadTimeoutMs(int readTimeoutMs) {
        this.readTimeoutMs = readTimeoutMs;
    }

    public int getReconnectIntervalMs() {
        return reconnectIntervalMs;
    }

    public void setReconnectIntervalMs(int reconnectIntervalMs) {
        this.reconnectIntervalMs = reconnectIntervalMs;
    }

    /** 展示用端点字符串 host:port */
    public String endpoint() {
        return host + ":" + port;
    }
}
