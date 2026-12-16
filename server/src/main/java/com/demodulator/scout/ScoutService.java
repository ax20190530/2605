package com.demodulator.scout;

import com.demodulator.channel.Channel;
import com.demodulator.channel.ChannelService;
import com.demodulator.common.BusinessException;
import com.demodulator.common.PageResult;
import com.demodulator.log.LogService;
import javax.persistence.criteria.Predicate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 侦察底数管理：分页查询（非实时）、增删改、红白名单、一键控守
 */
@Service
public class ScoutService {

    private final ScoutRecordRepository repository;
    private final ChannelService channelService;
    private final LogService logService;

    public ScoutService(ScoutRecordRepository repository, ChannelService channelService, LogService logService) {
        this.repository = repository;
        this.channelService = channelService;
        this.logService = logService;
    }

    public static class ScoutRequest {
        public Long freq;
        public Long bw;
        public Integer sym;
        public String carrier;
        public String spec;
        public String frame;
        public Double snr;
        public Integer level;
        public Integer rf;
        public String status;
        public String note;

        public ScoutRequest() {
        }

        public Long freq() {
            return freq;
        }

        public Long bw() {
            return bw;
        }

        public Integer sym() {
            return sym;
        }

        public String carrier() {
            return carrier;
        }

        public String spec() {
            return spec;
        }

        public String frame() {
            return frame;
        }

        public Double snr() {
            return snr;
        }

        public Integer level() {
            return level;
        }

        public Integer rf() {
            return rf;
        }

        public String status() {
            return status;
        }

        public String note() {
            return note;
        }
    }

    public static class ListRequest {
        public String type;

        public ListRequest() {
        }

        public String type() {
            return type;
        }
    }

    public static class GuardResult {
        public final ScoutRecord record;
        public final Channel channel;
        public final String message;

        public GuardResult(ScoutRecord record, Channel channel, String message) {
            this.record = record;
            this.channel = channel;
            this.message = message;
        }

        public ScoutRecord record() {
            return record;
        }

        public Channel channel() {
            return channel;
        }

        public String message() {
            return message;
        }
    }

    public static class Stats {
        public final long total;
        public final long red;
        public final long white;
        public final long none;

        public Stats(long total, long red, long white, long none) {
            this.total = total;
            this.red = red;
            this.white = white;
            this.none = none;
        }

        public long total() {
            return total;
        }

        public long red() {
            return red;
        }

        public long white() {
            return white;
        }

        public long none() {
            return none;
        }
    }

    public PageResult<ScoutRecord> page(int page, int size, String keyword, String listType) {
        Specification<ScoutRecord> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if ("red".equalsIgnoreCase(listType)) {
                predicates.add(cb.equal(root.get("listType"), "red"));
            } else if ("white".equalsIgnoreCase(listType)) {
                predicates.add(cb.equal(root.get("listType"), "white"));
            } else if ("none".equalsIgnoreCase(listType)) {
                predicates.add(cb.isNull(root.get("listType")));
            }
            if (keyword != null && !keyword.trim().isEmpty()) {
                String like = "%" + keyword.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("carrier")), like),
                        cb.like(cb.lower(root.get("spec")), like),
                        cb.like(cb.lower(root.get("frame")), like),
                        cb.like(cb.lower(root.get("status")), like),
                        cb.like(cb.lower(root.get("note")), like),
                        cb.like(root.get("freq").as(String.class), like),
                        cb.like(root.get("bw").as(String.class), like),
                        cb.like(root.get("sym").as(String.class), like),
                        cb.like(root.get("rf").as(String.class), like)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize,
                Sort.by(Sort.Direction.DESC, "recordTime").and(Sort.by(Sort.Direction.DESC, "id")));
        Page<ScoutRecord> result = repository.findAll(specification, pageable);
        return PageResult.of(result);
    }

    public ScoutRecord get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new BusinessException("侦察底数记录 #" + id + " 不存在"));
    }

    @Transactional
    public ScoutRecord create(ScoutRequest request) {
        ScoutRecord record = new ScoutRecord();
        apply(record, request);
        record.setRecordTime(LocalDateTime.now());
        ScoutRecord saved = repository.save(record);
        logService.record("侦察底数", "INFO",
                "新增侦察底数记录 #" + saved.getId() + "，频点 " + saved.getFreq() + " kHz");
        return saved;
    }

    @Transactional
    public ScoutRecord update(Long id, ScoutRequest request) {
        ScoutRecord record = get(id);
        apply(record, request);
        ScoutRecord saved = repository.save(record);
        logService.record("侦察底数", "INFO", "编辑侦察底数记录 #" + id);
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        ScoutRecord record = get(id);
        repository.delete(record);
        logService.record("侦察底数", "WARN", "删除侦察底数记录 #" + id);
    }

    /** 红白名单标记：red / white / none */
    @Transactional
    public ScoutRecord markList(Long id, String type) {
        ScoutRecord record = get(id);
        String normalized = type == null ? "none" : type.trim().toLowerCase();
        if ("red".equals(normalized)) {
            record.setListType("red");
            logService.record("通道配置", "INFO", "信号 " + id + " 加入红名单");
        } else if ("white".equals(normalized)) {
            record.setListType("white");
            logService.record("通道配置", "INFO", "信号 " + id + " 加入白名单");
        } else if ("none".equals(normalized)) {
            String previous = record.getListType();
            record.setListType(null);
            if ("red".equals(previous)) {
                logService.record("通道配置", "INFO", "信号 " + id + " 移出红名单");
            } else if ("white".equals(previous)) {
                logService.record("通道配置", "INFO", "信号 " + id + " 移出白名单");
            }
        } else {
            throw new BusinessException("名单类型仅支持 red / white / none");
        }
        return repository.save(record);
    }

    /** 一键控守：把记录配置到首个空闲通道 */
    @Transactional
    public GuardResult guard(Long id) {
        ScoutRecord record = get(id);
        Channel channel;
        try {
            channel = channelService.assign(record.getFreq(), record.getRf(), record.getSym(), record.getCarrier());
        } catch (BusinessException ex) {
            logService.record("通道配置", "WARN",
                    "侦察底数记录 " + id + " 一键控守失败：无空闲通道");
            throw ex;
        }
        String message = "侦察底数记录 " + id + " 一键控守到通道 " + channel.getCh()
                + "，频点 " + record.getFreq() + " kHz";
        logService.record("通道配置", "INFO", message);
        return new GuardResult(record, channel, message);
    }

    public List<ScoutRecord> lists(String type) {
        return repository.findAll((root, query, cb) -> cb.equal(root.get("listType"), type),
                Sort.by(Sort.Direction.DESC, "recordTime"));
    }

    public Map<String, Object> listOverview() {
        List<ScoutRecord> red = lists("red");
        List<ScoutRecord> white = lists("white");
        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("red", red);
        overview.put("white", white);
        overview.put("redCount", red.size());
        overview.put("whiteCount", white.size());
        return overview;
    }

    public Stats stats() {
        long total = repository.count();
        long red = repository.countByListType("red");
        long white = repository.countByListType("white");
        return new Stats(total, red, white, total - red - white);
    }

    private void apply(ScoutRecord record, ScoutRequest request) {
        if (request.freq() == null) {
            throw new BusinessException("请填写有效的中心频点");
        }
        record.setFreq(request.freq());
        record.setBw(request.bw() == null ? 0L : request.bw());
        record.setSym(request.sym() == null ? 0 : request.sym());
        record.setCarrier(request.carrier());
        record.setSpec(request.spec());
        record.setFrame(request.frame());
        record.setSnr(request.snr() == null ? 0.0 : request.snr());
        record.setLevel(request.level() == null ? 0 : request.level());
        record.setRf(request.rf() == null ? 1 : request.rf());
        record.setStatus(request.status() == null || request.status().trim().isEmpty() ? "等待" : request.status());
        record.setNote(request.note());
    }
}
