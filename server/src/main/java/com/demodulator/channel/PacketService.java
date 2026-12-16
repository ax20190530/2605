package com.demodulator.channel;

import com.demodulator.common.BusinessException;
import com.demodulator.common.PageResult;
import com.demodulator.link.LinkRegistry;
import com.demodulator.log.LogService;
import com.demodulator.ws.WsPushService;
import javax.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 阅报查询：TCP 收报（两阶段） + WebSocket 解析回填、历史阅报分页
 */
@Service
public class PacketService {

    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final PacketRepository packetRepository;
    private final LogService logService;
    private final WsPushService wsPushService;
    private final LinkRegistry linkRegistry;
    private final AtomicLong streamSeq = new AtomicLong(0);

    /** 待解析报文的协议画像（报文入库时确定，解析阶段回填） */
    private final Map<Long, ProtocolProfile> pendingProfiles = new ConcurrentHashMap<>();

    public PacketService(PacketRepository packetRepository, LogService logService,
                         WsPushService wsPushService, LinkRegistry linkRegistry) {
        this.packetRepository = packetRepository;
        this.logService = logService;
        this.wsPushService = wsPushService;
        this.linkRegistry = linkRegistry;
    }

    public static class ProtocolProfile {
        public final String app;
        public final String termPort;
        public final String trans;
        public final String dstPort;
        public final String srcPort;

        public ProtocolProfile(String app, String termPort, String trans, String dstPort, String srcPort) {
            this.app = app;
            this.termPort = termPort;
            this.trans = trans;
            this.dstPort = dstPort;
            this.srcPort = srcPort;
        }

        public String app() {
            return app;
        }

        public String termPort() {
            return termPort;
        }

        public String trans() {
            return trans;
        }

        public String dstPort() {
            return dstPort;
        }

        public String srcPort() {
            return srcPort;
        }
    }

    private static final List<ProtocolProfile> PROFILES = Collections.unmodifiableList(Arrays.asList(
            new ProtocolProfile("SNMP", "161", "UDP", "162", "50001"),
            new ProtocolProfile("FTP", "21", "TCP", "21", "50012"),
            new ProtocolProfile("HTTP", "80", "TCP", "8080", "50123"),
            new ProtocolProfile("DNS", "53", "UDP", "53", "50234"),
            new ProtocolProfile("NTP", "123", "UDP", "123", "50345"),
            new ProtocolProfile("TELNET", "23", "TCP", "23", "50456"),
            new ProtocolProfile("MQTT", "1883", "TCP", "1883", "50567"),
            new ProtocolProfile("SSH", "22", "TCP", "22", "50678")));

    public static class ReceiveRequest {
        public Long freq;
        public String name;
        public String modem;

        public ReceiveRequest() {
        }

        public ReceiveRequest(Long freq, String name, String modem) {
            this.freq = freq;
            this.name = name;
            this.modem = modem;
        }

        public Long freq() {
            return freq;
        }

        public String name() {
            return name;
        }

        public String modem() {
            return modem;
        }
    }

    public static class PacketSummary {
        public final long total;
        public final long espTotal;

        public PacketSummary(long total, long espTotal) {
            this.total = total;
            this.espTotal = espTotal;
        }

        public long total() {
            return total;
        }

        public long espTotal() {
            return espTotal;
        }
    }

    public PageResult<Packet> query(String mode, String keyword, String startDate, String endDate,
                                    String proto, String anomaly, int page, int size) {
        boolean history = "history".equalsIgnoreCase(mode);
        Specification<Packet> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("history"), history));
            if (startDate != null && !startDate.trim().isEmpty()) {
                LocalDateTime start = LocalDate.parse(startDate.trim()).atStartOfDay();
                predicates.add(cb.greaterThanOrEqualTo(root.get("packetTime"), start));
            }
            if (endDate != null && !endDate.trim().isEmpty()) {
                LocalDateTime end = LocalDate.parse(endDate.trim()).atTime(LocalTime.MAX);
                predicates.add(cb.lessThanOrEqualTo(root.get("packetTime"), end));
            }
            if ("esp".equalsIgnoreCase(proto)) {
                predicates.add(cb.equal(root.get("proto"), "ESP"));
            } else if ("flat".equalsIgnoreCase(proto)) {
                predicates.add(cb.or(cb.isNull(root.get("proto")), cb.notEqual(root.get("proto"), "ESP")));
            }
            if (anomaly != null && !anomaly.trim().isEmpty()) {
                predicates.add(cb.equal(root.get("anomaly"), anomaly.trim()));
            }
            if (keyword != null && !keyword.trim().isEmpty()) {
                String like = "%" + keyword.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), like),
                        cb.like(cb.lower(root.get("app")), like),
                        cb.like(cb.lower(root.get("termId")), like),
                        cb.like(cb.lower(root.get("termPort")), like),
                        cb.like(cb.lower(root.get("dstMac")), like),
                        cb.like(cb.lower(root.get("dstIp")), like),
                        cb.like(cb.lower(root.get("dstPort")), like),
                        cb.like(cb.lower(root.get("srcMac")), like),
                        cb.like(cb.lower(root.get("srcIp")), like),
                        cb.like(cb.lower(root.get("srcPort")), like),
                        cb.like(cb.lower(root.get("trans")), like),
                        cb.like(cb.lower(root.get("modem")), like),
                        cb.like(cb.lower(root.get("spi")), like),
                        cb.like(cb.lower(root.get("anomaly")), like),
                        cb.like(root.get("freq").as(String.class), like)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(size, 200));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize,
                Sort.by(Sort.Direction.DESC, "packetTime").and(Sort.by(Sort.Direction.DESC, "id")));
        Page<Packet> result = packetRepository.findAll(specification, pageable);
        return PageResult.of(result);
    }

    public PacketSummary summary(String mode) {
        boolean history = "history".equalsIgnoreCase(mode);
        Specification<Packet> specification = (root, query, cb) -> cb.equal(root.get("history"), history);
        long total = packetRepository.count(specification);
        long esp = packetRepository.count(specification.and(
                (root, query, cb) -> cb.equal(root.get("proto"), "ESP")));
        return new PacketSummary(total, esp);
    }

    public Packet get(Long id) {
        return packetRepository.findById(id)
                .orElseThrow(() -> new BusinessException("报文 " + id + " 不存在"));
    }

    /** 第一阶段：TCP 接收报文入库，应用协议与端口待解析 */
    @Transactional
    public Packet receive(ReceiveRequest request) {
        Packet template = packetRepository.findAll(
                        (root, query, cb) -> cb.and(cb.equal(root.get("history"), false),
                                cb.or(cb.isNull(root.get("proto")), cb.notEqual(root.get("proto"), "ESP"))),
                        PageRequest.of(0, 20))
                .stream().findAny().orElse(null);

        ProtocolProfile profile = PROFILES.get(
                ThreadLocalRandom.current().nextInt(PROFILES.size()));

        Packet packet = new Packet();
        packet.setPacketTime(LocalDateTime.now());
        packet.setFreq(request != null && request.freq() != null ? request.freq()
                : (template == null ? 1120500L : template.getFreq()));
        packet.setName(request != null && request.name() != null && !request.name().trim().isEmpty()
                ? request.name() : (template == null ? "遥测终端" : template.getName()));
        packet.setModem(request != null && request.modem() != null && !request.modem().trim().isEmpty()
                ? request.modem() : (template == null ? "调制解调器A" : template.getModem()));
        packet.setDstMac(template == null ? "00:1A:2B:3C:4D:5E" : template.getDstMac());
        packet.setDstIp(template == null ? "192.168.10.11" : template.getDstIp());
        packet.setSrcMac(template == null ? "00:1A:2B:3C:4D:01" : template.getSrcMac());
        packet.setSrcIp(template == null ? "192.168.10.100" : template.getSrcIp());
        packet.setTermId("TCP-" + String.format("%04d", streamSeq.incrementAndGet()));
        packet.setApp("");
        packet.setTermPort("—");
        packet.setDstPort("—");
        packet.setSrcPort("—");
        packet.setTrans("—");
        packet.setHistory(false);
        packet.setParsing(true);
        Packet saved = packetRepository.save(packet);
        pendingProfiles.put(saved.getId(), profile);
        linkRegistry.touch("packet");
        return saved;
    }

    /** 第二阶段：解析报文并推送 /ws/parse */
    @Transactional
    public Packet parse(Long id) {
        Packet packet = get(id);
        if ("ESP".equals(packet.getProto())) {
            throw new BusinessException("ESP 加密报文载荷不可解析");
        }
        ProtocolProfile profile = pendingProfiles.remove(id);
        if (profile == null) {
            profile = PROFILES.get(ThreadLocalRandom.current().nextInt(PROFILES.size()));
        }
        packet.setApp(profile.app());
        packet.setTermPort(profile.termPort());
        packet.setTrans(profile.trans());
        packet.setDstPort(profile.dstPort());
        packet.setSrcPort(profile.srcPort());
        packet.setParsing(false);
        Packet saved = packetRepository.save(packet);
        linkRegistry.touch("parse");
        logService.record("信息解析", "INFO",
                "报文 " + saved.getTermId() + " 解析完成：应用协议 " + saved.getApp());

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("channel", "parse");
        payload.put("id", saved.getId());
        payload.put("time", saved.getPacketTime().format(FULL));
        payload.put("freq", saved.getFreq());
        payload.put("name", saved.getName());
        payload.put("termId", saved.getTermId());
        payload.put("app", saved.getApp());
        payload.put("termPort", saved.getTermPort());
        payload.put("dstPort", saved.getDstPort());
        payload.put("srcPort", saved.getSrcPort());
        payload.put("trans", saved.getTrans());
        payload.put("parsing", false);
        wsPushService.pushParse(payload);
        return saved;
    }
}
