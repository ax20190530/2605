package com.demodulator.acquisition;

import com.demodulator.command.CommandService;
import com.demodulator.common.BusinessException;
import com.demodulator.log.LogService;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 采集配置：AD / DDC / 解调 / 译码采集、24 路通道绑定、存储配置、采集任务、启停采集
 */
@Service
public class AcqService {

    private static final int ACQ_CHANNEL_TOTAL = 24;
    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final AcqConfigRepository configRepository;
    private final AcqTaskRepository taskRepository;
    private final AcqLogRepository logRepository;
    private final LogService logService;
    private final CommandService commandService;

    public AcqService(AcqConfigRepository configRepository, AcqTaskRepository taskRepository,
                      AcqLogRepository logRepository, LogService logService, CommandService commandService) {
        this.configRepository = configRepository;
        this.taskRepository = taskRepository;
        this.logRepository = logRepository;
        this.logService = logService;
        this.commandService = commandService;
    }

    public static class AcqConfigView {
        public final Integer uid;
        public final Integer no;
        public final Boolean ad;
        public final Boolean ddc;
        public final Boolean demod;
        public final Boolean decode;
        public final String source;
        public final Double center;
        public final Double bandwidth;
        public final Double sampleRate;
        public final Integer gain;
        public final String path;
        public final String filename;
        public final List<Integer> channels;
        public final Boolean running;
        public final String updatedAt;

        public AcqConfigView(Integer uid, Integer no, Boolean ad, Boolean ddc, Boolean demod, Boolean decode,
                             String source, Double center, Double bandwidth, Double sampleRate, Integer gain,
                             String path, String filename, List<Integer> channels, Boolean running,
                             String updatedAt) {
            this.uid = uid;
            this.no = no;
            this.ad = ad;
            this.ddc = ddc;
            this.demod = demod;
            this.decode = decode;
            this.source = source;
            this.center = center;
            this.bandwidth = bandwidth;
            this.sampleRate = sampleRate;
            this.gain = gain;
            this.path = path;
            this.filename = filename;
            this.channels = channels;
            this.running = running;
            this.updatedAt = updatedAt;
        }

        public Integer uid() {
            return uid;
        }

        public Integer no() {
            return no;
        }

        public Boolean ad() {
            return ad;
        }

        public Boolean ddc() {
            return ddc;
        }

        public Boolean demod() {
            return demod;
        }

        public Boolean decode() {
            return decode;
        }

        public String source() {
            return source;
        }

        public Double center() {
            return center;
        }

        public Double bandwidth() {
            return bandwidth;
        }

        public Double sampleRate() {
            return sampleRate;
        }

        public Integer gain() {
            return gain;
        }

        public String path() {
            return path;
        }

        public String filename() {
            return filename;
        }

        public List<Integer> channels() {
            return channels;
        }

        public Boolean running() {
            return running;
        }

        public String updatedAt() {
            return updatedAt;
        }
    }

    public static class AcqConfigRequest {
        public Boolean ad;
        public Boolean ddc;
        public Boolean demod;
        public Boolean decode;
        public String source;
        public Double center;
        public Double bandwidth;
        public Integer gain;
        public String path;
        public String filename;
        public List<Integer> channels;

        public AcqConfigRequest() {
        }

        public Boolean ad() {
            return ad;
        }

        public Boolean ddc() {
            return ddc;
        }

        public Boolean demod() {
            return demod;
        }

        public Boolean decode() {
            return decode;
        }

        public String source() {
            return source;
        }

        public Double center() {
            return center;
        }

        public Double bandwidth() {
            return bandwidth;
        }

        public Integer gain() {
            return gain;
        }

        public String path() {
            return path;
        }

        public String filename() {
            return filename;
        }

        public List<Integer> channels() {
            return channels;
        }
    }

    public static class AcqTaskView {
        public final String file;
        public final String size;
        public final String duration;
        public final String path;
        public final Long freq;
        public final Long bw;
        public final Long fs;

        public AcqTaskView(String file, String size, String duration, String path, Long freq, Long bw, Long fs) {
            this.file = file;
            this.size = size;
            this.duration = duration;
            this.path = path;
            this.freq = freq;
            this.bw = bw;
            this.fs = fs;
        }

        public String file() {
            return file;
        }

        public String size() {
            return size;
        }

        public String duration() {
            return duration;
        }

        public String path() {
            return path;
        }

        public Long freq() {
            return freq;
        }

        public Long bw() {
            return bw;
        }

        public Long fs() {
            return fs;
        }
    }

    public static class AcqLogEntry {
        public final String time;
        public final String ch;
        public final String op;
        public final String res;

        public AcqLogEntry(String time, String ch, String op, String res) {
            this.time = time;
            this.ch = ch;
            this.op = op;
            this.res = res;
        }

        public String time() {
            return time;
        }

        public String ch() {
            return ch;
        }

        public String op() {
            return op;
        }

        public String res() {
            return res;
        }
    }

    public static class AcqActionView {
        public final AcqConfigView config;
        public final String message;
        public final CommandService.CommandState command;

        public AcqActionView(AcqConfigView config, String message, CommandService.CommandState command) {
            this.config = config;
            this.message = message;
            this.command = command;
        }

        public AcqConfigView config() {
            return config;
        }

        public String message() {
            return message;
        }

        public CommandService.CommandState command() {
            return command;
        }
    }

    public List<AcqConfigView> configs() {
        return configRepository.findAllByOrderByNoAsc().stream().map(this::toView)
                .collect(Collectors.toList());
    }

    public AcqConfigView config(int uid) {
        return toView(getConfig(uid));
    }

    @Transactional
    public AcqConfigView update(int uid, AcqConfigRequest request) {
        AcqConfig config = getConfig(uid);
        config.setAd(Boolean.TRUE.equals(request.ad()));
        config.setDdc(Boolean.TRUE.equals(request.ddc()));
        config.setDemod(Boolean.TRUE.equals(request.demod()));
        config.setDecode(Boolean.TRUE.equals(request.decode()));
        if (request.source() != null && !request.source().trim().isEmpty()) {
            config.setSource(request.source().trim());
        }
        if (request.center() != null) {
            config.setCenter(request.center());
        }
        if (request.bandwidth() != null) {
            config.setBandwidth(request.bandwidth());
            config.setSampleRate(request.bandwidth() * 2.5);
        }
        if (request.gain() != null) {
            config.setGain(request.gain());
        }
        if (request.path() != null) {
            config.setPath(request.path().trim());
        }
        if (request.filename() != null) {
            config.setFilename(request.filename().trim());
        }
        boolean collectEnabled = config.getDdc() || config.getDemod() || config.getDecode();
        List<Integer> channels = request.channels() == null ? Collections.<Integer>emptyList() : request.channels();
        if (!collectEnabled) {
            channels = Collections.emptyList();
        }
        for (Integer channel : channels) {
            if (channel == null || channel < 1 || channel > ACQ_CHANNEL_TOTAL) {
                throw new BusinessException("控守通道号必须在 1 ~ " + ACQ_CHANNEL_TOTAL + " 之间");
            }
        }
        config.setBindChannels(channels.stream().distinct().sorted()
                .map(String::valueOf).collect(Collectors.joining(",")));
        config.setUpdatedAt(LocalDateTime.now());
        AcqConfig saved = configRepository.save(config);
        logService.record("采集", "INFO", "采集通道 " + saved.getNo() + " 采集配置已保存（未启动采集）");
        return toView(saved);
    }

    @Transactional
    public AcqActionView start(int uid) {
        AcqConfig config = getConfig(uid);
        if (!config.getDdc() && !config.getAd()) {
            writeAcqLog(config.getNo(), "开始采集失败：未开启 DDC/AD 采集", "失败");
            logService.record("采集", "WARN",
                    "采集通道 " + config.getNo() + " 开始采集失败：未开启 DDC/AD 采集");
            throw new BusinessException("未开启 DDC/AD 采集，无法开始采集");
        }
        config.setRunning(true);
        config.setUpdatedAt(LocalDateTime.now());
        AcqConfig saved = configRepository.save(config);
        writeAcqLog(saved.getNo(), "开始采集", "成功");
        String message = "采集通道 " + saved.getNo() + " 开始采集";
        logService.record("采集", "INFO", message);
        CommandService.CommandState command = commandService.dispatch(message);
        return new AcqActionView(toView(saved), message, command);
    }

    @Transactional
    public AcqActionView stop(int uid) {
        AcqConfig config = getConfig(uid);
        config.setRunning(false);
        config.setUpdatedAt(LocalDateTime.now());
        AcqConfig saved = configRepository.save(config);
        writeAcqLog(saved.getNo(), "停止采集", "成功");
        String message = "采集通道 " + saved.getNo() + " 停止采集";
        logService.record("采集", "INFO", message);
        CommandService.CommandState command = commandService.dispatch(message);
        return new AcqActionView(toView(saved), message, command);
    }

    public List<AcqTaskView> tasks() {
        return taskRepository.findAll().stream()
                .sorted((a, b) -> a.getId().compareTo(b.getId()))
                .map(task -> new AcqTaskView(task.getFileName(), task.getFileSize(), task.getDuration(),
                        task.getStorePath(), task.getCenterFreq(), task.getBandwidth(), task.getSampleRate()))
                .collect(Collectors.toList());
    }

    public List<AcqLogEntry> logs(int limit) {
        int size = Math.max(1, Math.min(limit, 80));
        return logRepository.findByOrderByLogTimeDescIdDesc(PageRequest.of(0, size)).stream()
                .map(log -> new AcqLogEntry(log.getLogTime().format(CLOCK), log.getChannelName(),
                        log.getOp(), log.getResult()))
                .collect(Collectors.toList());
    }

    private AcqConfig getConfig(int uid) {
        return configRepository.findById(uid)
                .orElseThrow(() -> new BusinessException("采集通道 " + uid + " 不存在"));
    }

    private void writeAcqLog(int no, String op, String result) {
        AcqLog log = new AcqLog();
        log.setLogTime(LocalDateTime.now());
        log.setChannelName("通道" + no);
        log.setOp(op);
        log.setResult(result);
        logRepository.save(log);
    }

    private AcqConfigView toView(AcqConfig config) {
        List<Integer> channels = parseChannels(config.getBindChannels());
        return new AcqConfigView(config.getUid(), config.getNo(), config.getAd(), config.getDdc(),
                config.getDemod(), config.getDecode(), config.getSource(), config.getCenter(),
                config.getBandwidth(), config.getSampleRate(), config.getGain(), config.getPath(),
                config.getFilename(), channels, config.getRunning(),
                config.getUpdatedAt() == null ? null : config.getUpdatedAt().format(FULL));
    }

    private List<Integer> parseChannels(String text) {
        if (text == null || text.trim().isEmpty()) {
            return new ArrayList<>();
        }
        return Arrays.stream(text.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(Integer::valueOf)
                .collect(Collectors.toList());
    }
}
