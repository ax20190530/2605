package com.demodulator.log;

import com.demodulator.common.PageResult;
import com.demodulator.common.Result;
import javax.persistence.criteria.Predicate;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 日志审计：分页 + 条件筛选 + 导出
 */
@RestController
@RequestMapping("/api/audit")
public class AuditController {

    private static final DateTimeFormatter FILE_STAMP = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final SysLogRepository repository;

    public AuditController(SysLogRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/logs")
    public Result<PageResult<LogService.LogEntry>> logs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String level,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(size, 200));
        Pageable pageable = PageRequest.of(safePage - 1, safeSize,
                Sort.by(Sort.Direction.DESC, "logTime").and(Sort.by(Sort.Direction.DESC, "id")));
        Page<SysLog> result = repository.findAll(
                buildSpecification(level, type, keyword, startDate, endDate), pageable);
        return Result.ok(PageResult.of(result.map(LogService::of)));
    }

    @GetMapping("/logs/export")
    public void export(@RequestParam(required = false) String level,
                       @RequestParam(required = false) String type,
                       @RequestParam(required = false) String keyword,
                       @RequestParam(required = false) String startDate,
                       @RequestParam(required = false) String endDate,
                       HttpServletResponse response) throws IOException {
        Pageable pageable = PageRequest.of(0, 5000,
                Sort.by(Sort.Direction.DESC, "logTime").and(Sort.by(Sort.Direction.DESC, "id")));
        List<SysLog> logs = repository.findAll(
                buildSpecification(level, type, keyword, startDate, endDate), pageable).getContent();

        String fileName = "audit-" + LocalDateTime.now().format(FILE_STAMP) + ".csv";
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"" + fileName + "\"; filename*=UTF-8''"
                        + URLEncoder.encode(fileName, StandardCharsets.UTF_8.name()));
        try (PrintWriter writer = response.getWriter()) {
            writer.write('\ufeff');
            writer.println("时间,级别,类型,内容");
            for (SysLog log : logs) {
                writer.println(String.join(",",
                        csv(log.getLogTime().format(LogService.FULL)),
                        csv(log.getLevel()),
                        csv(log.getType()),
                        csv(log.getContent())));
            }
            writer.flush();
        }
    }

    @GetMapping("/types")
    public Result<Map<String, Object>> types() {
        List<String> levels = Arrays.asList("INFO", "WARN", "ERROR");
        List<String> types = Arrays.asList("硬件状态", "软件状态", "存储", "通道配置", "采集", "频谱配置",
                "侦察底数", "数据管理", "射频配置", "系统自检", "配置下发", "信息解析", "登录鉴权");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("levels", levels);
        payload.put("types", types);
        return Result.ok(payload);
    }

    private Specification<SysLog> buildSpecification(String level, String type, String keyword,
                                                     String startDate, String endDate) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (level != null && !level.trim().isEmpty()) {
                predicates.add(cb.equal(root.get("level"), level.trim().toUpperCase()));
            }
            if (type != null && !type.trim().isEmpty()) {
                predicates.add(cb.equal(root.get("type"), type.trim()));
            }
            if (keyword != null && !keyword.trim().isEmpty()) {
                String like = "%" + keyword.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("content")), like),
                        cb.like(cb.lower(root.get("type")), like),
                        cb.like(cb.lower(root.get("level")), like)));
            }
            if (startDate != null && !startDate.trim().isEmpty()) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("logTime"),
                        LocalDate.parse(startDate.trim()).atStartOfDay()));
            }
            if (endDate != null && !endDate.trim().isEmpty()) {
                predicates.add(cb.lessThanOrEqualTo(root.get("logTime"),
                        LocalDate.parse(endDate.trim()).atTime(LocalTime.MAX)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private String csv(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
