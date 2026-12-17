package com.demodulator.log;

import com.demodulator.link.LinkRegistry;
import com.demodulator.ws.WsPushService;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

/**
 * 日志服务：写库 + /ws/recon-log 实时推送。
 * 只有接口调用产生的日志才 api=true，前端通道实时日志只展示 api=true 的记录。
 */
@Service
public class LogService {

    public static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final SysLogRepository repository;
    private final WsPushService wsPushService;
    private final LinkRegistry linkRegistry;

    public LogService(SysLogRepository repository, WsPushService wsPushService, LinkRegistry linkRegistry) {
        this.repository = repository;
        this.wsPushService = wsPushService;
        this.linkRegistry = linkRegistry;
    }

    public static class LogEntry {
        public final String time;
        public final String level;
        public final String type;
        public final String content;
        public final Boolean api;

        public LogEntry(String time, String level, String type, String content, Boolean api) {
            this.time = time;
            this.level = level;
            this.type = type;
            this.content = content;
            this.api = api;
        }

        public String time() {
            return time;
        }

        public String level() {
            return level;
        }

        public String type() {
            return type;
        }

        public String content() {
            return content;
        }

        public Boolean api() {
            return api;
        }
    }

    public LogEntry record(String type, String level, String content) {
        return save(type, level, content, true);
    }

    public LogEntry recordSystem(String type, String level, String content) {
        return save(type, level, content, false);
    }

    private LogEntry save(String type, String level, String content, boolean api) {
        SysLog entity = new SysLog();
        entity.setLogTime(LocalDateTime.now());
        entity.setLevel(level);
        entity.setType(type);
        entity.setContent(content);
        entity.setApi(api);
        repository.save(entity);

        LogEntry entry = of(entity);
        linkRegistry.touch("audit");
        wsPushService.pushLog(entry.time(), entry.level(), entry.type(), entry.content(), entry.api());
        return entry;
    }

    public List<LogEntry> latest(int limit) {
        int size = Math.max(1, Math.min(limit, 300));
        return repository.findByOrderByLogTimeDescIdDesc(PageRequest.of(0, size))
                .stream().map(LogService::of).collect(Collectors.toList());
    }

    public List<LogEntry> latestApi(int limit) {
        int size = Math.max(1, Math.min(limit, 300));
        return repository.findByApiTrueOrderByLogTimeDescIdDesc(PageRequest.of(0, size))
                .stream().map(LogService::of).collect(Collectors.toList());
    }

    public static LogEntry of(SysLog entity) {
        return new LogEntry(entity.getLogTime().format(FULL), entity.getLevel(), entity.getType(),
                entity.getContent(), entity.getApi());
    }

    public static String shortTime(LocalDateTime time) {
        return time.format(SHORT);
    }
}
