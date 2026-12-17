package com.demodulator.link;

import com.demodulator.device.DeviceTcpProperties;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

/**
 * 数据链路状态登记：与前端 link.js 的 links 结构一一对应。
 * TCP 端口由外部采集/解调设备提供，演示环境统一以 connected 状态返回，指令链路单独维护下发状态。
 */
@Component
public class LinkRegistry {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");

    /** key, 名称, 协议, 端点 */
    private static final Map<String, String[]> DESCRIPTORS = new LinkedHashMap<>();

    static {
        DESCRIPTORS.put("scout", new String[] {"底数查询", "TCP", "10.10.20.31:9102"});
        DESCRIPTORS.put("channel", new String[] {"通道数据", "TCP", "10.10.20.31:9103"});
        DESCRIPTORS.put("packet", new String[] {"报文结果", "TCP", "10.10.20.31:9105"});
        DESCRIPTORS.put("parse", new String[] {"报文解析", "WebSocket", "ws://localhost:8080/ws/parse"});
        DESCRIPTORS.put("audit", new String[] {"自动侦察日志", "WebSocket", "ws://localhost:8080/ws/recon-log"});
    }

    /** 配置下发端点取自 device.tcp 配置（application.yml 可自定义） */
    public LinkRegistry(DeviceTcpProperties tcpProperties) {
        DESCRIPTORS.put("command", new String[] {"配置下发", "TCP", tcpProperties.endpoint()});
    }

    private final Map<String, AtomicLong> counters = new ConcurrentHashMap<>();
    private final Map<String, String> lastSeen = new ConcurrentHashMap<>();
    private volatile String commandState = "idle";
    private volatile String commandMessage = "待下发";

    public void touch(String key) {
        counters.computeIfAbsent(key, k -> new AtomicLong()).incrementAndGet();
        lastSeen.put(key, LocalTime.now().format(CLOCK));
    }

    public void command(String state, String message) {
        this.commandState = state;
        this.commandMessage = message;
        touch("command");
    }

    public String commandLast() {
        return lastSeen.getOrDefault("command", "—");
    }

    public static class LinkView {
        public final String key;
        public final String name;
        public final String proto;
        public final String endpoint;
        public final String state;
        public final long count;
        public final String last;
        public final String message;

        public LinkView(String key, String name, String proto, String endpoint, String state,
                        long count, String last, String message) {
            this.key = key;
            this.name = name;
            this.proto = proto;
            this.endpoint = endpoint;
            this.state = state;
            this.count = count;
            this.last = last;
            this.message = message;
        }

        public String key() {
            return key;
        }

        public String name() {
            return name;
        }

        public String proto() {
            return proto;
        }

        public String endpoint() {
            return endpoint;
        }

        public String state() {
            return state;
        }

        public long count() {
            return count;
        }

        public String last() {
            return last;
        }

        public String message() {
            return message;
        }
    }

    public List<LinkView> list() {
        List<LinkView> views = new ArrayList<>();
        DESCRIPTORS.forEach((key, meta) -> {
            boolean command = "command".equals(key);
            long count = counters.getOrDefault(key, new AtomicLong()).get();
            String last = lastSeen.getOrDefault(key, "—");
            views.add(new LinkView(key, meta[0], meta[1], meta[2],
                    command ? commandState : "connected", count, last,
                    command ? commandMessage : null));
        });
        return views;
    }

    public LinkView one(String key) {
        return list().stream().filter(v -> v.key().equals(key)).findFirst().orElse(null);
    }
}
