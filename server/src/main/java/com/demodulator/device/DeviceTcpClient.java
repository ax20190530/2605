package com.demodulator.device;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * 设备 TCP 客户端：服务启动后立即建立并维持长连接，之后按 reconnectIntervalMs（默认 3 秒）
 * 周期探活/重连；后台读线程以 3 秒读超时监听对端关闭或 IO 异常，收到对端回传数据直接丢弃；
 * 通道参数下发复用该长连接，发送瞬间未连接则立即同步尝试连接一次，仍失败抛出异常由调用方记录。
 */
@Component
public class DeviceTcpClient {

    private static final Logger log = LoggerFactory.getLogger(DeviceTcpClient.class);
    private static final long DEFAULT_RECONNECT_INTERVAL_MS = 3000L;

    private final DeviceTcpProperties properties;
    private final ApplicationEventPublisher eventPublisher;
    private final Object connectLock = new Object();
    private final Object ioLock = new Object();
    private final Object scheduleLock = new Object();

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "device-tcp-connect");
        thread.setDaemon(true);
        return thread;
    });

    private volatile Socket socket;
    private volatile Socket connectingSocket;
    private volatile OutputStream output;
    private volatile boolean connected;
    private volatile boolean stopped;
    /** 当前这一轮连接失败是否已打印过日志，避免每 3 秒重试失败时刷屏 */
    private volatile boolean failureLogged;
    private boolean reconnectScheduled;

    public DeviceTcpClient(DeviceTcpProperties properties, ApplicationEventPublisher eventPublisher) {
        this.properties = properties;
        this.eventPublisher = eventPublisher;
    }

    /** 服务一启动立即异步尝试建立 TCP 长连接（不阻塞 Spring Boot 启动） */
    @PostConstruct
    public void start() {
        scheduleReconnect(0L);
    }

    /** 发送整包：复用长连接；若发送瞬间未连接，立即同步试连一次，仍失败则抛出异常 */
    public void send(byte[] packet) throws Exception {
        if (!connected) {
            connectOnce();
        }
        Socket current;
        OutputStream out;
        synchronized (ioLock) {
            current = socket;
            out = output;
        }
        if (!connected || current == null || out == null) {
            throw new IOException("设备 TCP 未连接");
        }
        try {
            synchronized (ioLock) {
                out.write(packet);
                out.flush();
            }
        } catch (IOException ex) {
            handleDisconnect(current, "发送失败：" + messageOf(ex));
            throw ex;
        }
    }

    private long retryIntervalMs() {
        int configured = properties.getReconnectIntervalMs();
        return configured > 0 ? configured : DEFAULT_RECONNECT_INTERVAL_MS;
    }

    /** 调度一次后台连接尝试（延迟 delayMs，同一时刻只保留一个待执行任务） */
    private void scheduleReconnect(long delayMs) {
        if (stopped) {
            return;
        }
        synchronized (scheduleLock) {
            if (reconnectScheduled) {
                return;
            }
            reconnectScheduled = true;
            try {
                scheduler.schedule(this::backgroundConnect, delayMs, TimeUnit.MILLISECONDS);
            } catch (Exception ex) {
                reconnectScheduled = false;
            }
        }
    }

    private void backgroundConnect() {
        synchronized (scheduleLock) {
            reconnectScheduled = false;
        }
        if (stopped || connected) {
            return;
        }
        if (!connectOnce()) {
            scheduleReconnect(retryIntervalMs());
        }
    }

    /**
     * 尝试建立连接（后台重试与下发瞬间立即试连共用）
     *
     * @return 是否已连接
     */
    private boolean connectOnce() {
        synchronized (connectLock) {
            if (stopped || connected) {
                return connected;
            }
            Socket candidate = new Socket();
            connectingSocket = candidate;
            try {
                candidate.connect(new InetSocketAddress(properties.getHost(), properties.getPort()),
                        properties.getConnectTimeoutMs());
                candidate.setSoTimeout((int) retryIntervalMs());
                InputStream in = candidate.getInputStream();
                OutputStream out = candidate.getOutputStream();
                synchronized (ioLock) {
                    socket = candidate;
                    output = out;
                }
                connected = true;
                failureLogged = false;
                log.info("设备 TCP 已连接：{}", properties.endpoint());
                startReader(candidate, in);
                return true;
            } catch (Exception ex) {
                closeQuietly(candidate);
                if (!stopped && !failureLogged) {
                    failureLogged = true;
                    log.warn("设备 TCP 连接失败（{}）：{}，{} ms 后重试",
                            properties.endpoint(), messageOf(ex), retryIntervalMs());
                }
                return false;
            } finally {
                if (connectingSocket == candidate) {
                    connectingSocket = null;
                }
            }
        }
    }

    private void startReader(Socket target, InputStream in) {
        Thread reader = new Thread(() -> readLoop(target, in), "device-tcp-reader");
        reader.setDaemon(true);
        reader.start();
    }

    /** 读监听：3 秒无数据视为连接正常；读到 EOF/异常判定断开并触发重连；收到设备推送 JSON 按帧解析并发布事件 */
    private void readLoop(Socket target, InputStream in) {
        byte[] buffer = new byte[8192];
        JsonFrameAccumulator accumulator = new JsonFrameAccumulator();
        try {
            while (!stopped) {
                try {
                    int read = in.read(buffer);
                    if (read < 0) {
                        throw new EOFException("对端关闭连接");
                    }
                    log.info("TCP 收到设备数据（{}）：{} 字节", properties.endpoint(), read);
                    for (String frame : accumulator.append(buffer, read)) {
                        log.debug("TCP 收到设备 JSON 报文（{}）：{}", properties.endpoint(), frame);
                        try {
                            eventPublisher.publishEvent(new TcpJsonMessageEvent(frame));
                        } catch (Exception ex) {
                            log.warn("TCP 设备报文处理失败（{}）：{}", properties.endpoint(), messageOf(ex));
                        }
                    }
                } catch (SocketTimeoutException idleTimeout) {
                    if (target.isClosed() || !target.isConnected()) {
                        throw new IOException("连接已失效");
                    }
                }
            }
        } catch (Exception ex) {
            if (!stopped) {
                handleDisconnect(target, messageOf(ex));
            }
        }
    }

    private void handleDisconnect(Socket target, String reason) {
        boolean wasConnected;
        synchronized (ioLock) {
            if (socket != target) {
                return;
            }
            wasConnected = connected;
            connected = false;
            socket = null;
            output = null;
        }
        closeQuietly(target);
        if (wasConnected && !stopped) {
            failureLogged = false;
            log.warn("设备 TCP 连接已断开（{}）：{}，{} ms 后重连",
                    properties.endpoint(), reason, retryIntervalMs());
            scheduleReconnect(retryIntervalMs());
        }
    }

    private static String messageOf(Throwable ex) {
        String message = ex.getMessage();
        return (message == null || message.isEmpty()) ? ex.getClass().getSimpleName() : message;
    }

    private static void closeQuietly(Socket target) {
        if (target == null) {
            return;
        }
        try {
            target.close();
        } catch (IOException ignored) {
            // 忽略关闭异常
        }
    }

    @PreDestroy
    public void shutdown() {
        stopped = true;
        scheduler.shutdownNow();
        Socket current;
        Socket connecting;
        synchronized (ioLock) {
            current = socket;
            connecting = connectingSocket;
            connected = false;
            socket = null;
            output = null;
        }
        closeQuietly(current);
        closeQuietly(connecting);
    }
}
