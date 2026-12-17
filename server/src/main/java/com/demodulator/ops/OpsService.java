package com.demodulator.ops;

import com.demodulator.command.CommandService;
import com.demodulator.common.BusinessException;
import com.demodulator.log.LogService;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 运维运控：设备监控（硬件 / 软件 / 统一自检）、数据管理配置（存储 / 射频）、服务器状态日志
 */
@Service
public class OpsService {

    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final DeviceHwRepository hwRepository;
    private final DeviceSwRepository swRepository;
    private final StorageConfigRepository storageRepository;
    private final RfConfigRepository rfRepository;
    private final StateLogRepository stateLogRepository;
    private final LogService logService;
    private final CommandService commandService;

    public OpsService(DeviceHwRepository hwRepository, DeviceSwRepository swRepository,
                      StorageConfigRepository storageRepository, RfConfigRepository rfRepository,
                      StateLogRepository stateLogRepository, LogService logService,
                      CommandService commandService) {
        this.hwRepository = hwRepository;
        this.swRepository = swRepository;
        this.storageRepository = storageRepository;
        this.rfRepository = rfRepository;
        this.stateLogRepository = stateLogRepository;
        this.logService = logService;
        this.commandService = commandService;
    }

    public static class MetricView {
        public final String label;
        public final String value;

        public MetricView(String label, String value) {
            this.label = label;
            this.value = value;
        }

        public String label() {
            return label;
        }

        public String value() {
            return value;
        }
    }

    public static class HwItemView {
        public final String name;
        public final String icon;
        public final String status;
        public final String sub;
        public final MetricView metric;
        public final Integer bar;

        public HwItemView(String name, String icon, String status, String sub, MetricView metric, Integer bar) {
            this.name = name;
            this.icon = icon;
            this.status = status;
            this.sub = sub;
            this.metric = metric;
            this.bar = bar;
        }

        public String name() {
            return name;
        }

        public String icon() {
            return icon;
        }

        public String status() {
            return status;
        }

        public String sub() {
            return sub;
        }

        public MetricView metric() {
            return metric;
        }

        public Integer bar() {
            return bar;
        }
    }

    public static class HwGroupView {
        public final String key;
        public final String title;
        public final String note;
        public final List<HwItemView> items;

        public HwGroupView(String key, String title, String note, List<HwItemView> items) {
            this.key = key;
            this.title = title;
            this.note = note;
            this.items = items;
        }

        public String key() {
            return key;
        }

        public String title() {
            return title;
        }

        public String note() {
            return note;
        }

        public List<HwItemView> items() {
            return items;
        }
    }

    public static class SwView {
        public final Long id;
        public final String name;
        public final String status;
        public final String startTime;
        public final long durationSeconds;
        public final String duration;
        public final String cpu;
        public final String mem;

        public SwView(Long id, String name, String status, String startTime, long durationSeconds,
                      String duration, String cpu, String mem) {
            this.id = id;
            this.name = name;
            this.status = status;
            this.startTime = startTime;
            this.durationSeconds = durationSeconds;
            this.duration = duration;
            this.cpu = cpu;
            this.mem = mem;
        }

        public Long id() {
            return id;
        }

        public String name() {
            return name;
        }

        public String status() {
            return status;
        }

        public String startTime() {
            return startTime;
        }

        public long durationSeconds() {
            return durationSeconds;
        }

        public String duration() {
            return duration;
        }

        public String cpu() {
            return cpu;
        }

        public String mem() {
            return mem;
        }
    }

    public static class StateLogView {
        public final String time;
        public final String fullTime;
        public final String obj;
        public final String type;
        public final String param;
        public final String result;

        public StateLogView(String time, String fullTime, String obj, String type, String param, String result) {
            this.time = time;
            this.fullTime = fullTime;
            this.obj = obj;
            this.type = type;
            this.param = param;
            this.result = result;
        }

        public String time() {
            return time;
        }

        public String fullTime() {
            return fullTime;
        }

        public String obj() {
            return obj;
        }

        public String type() {
            return type;
        }

        public String param() {
            return param;
        }

        public String result() {
            return result;
        }
    }

    public static class SelfCheckResult {
        public final boolean ok;
        public final int hwOk;
        public final int hwTotal;
        public final int swOk;
        public final int swTotal;
        public final String time;
        public final String message;

        public SelfCheckResult(boolean ok, int hwOk, int hwTotal, int swOk, int swTotal, String time,
                               String message) {
            this.ok = ok;
            this.hwOk = hwOk;
            this.hwTotal = hwTotal;
            this.swOk = swOk;
            this.swTotal = swTotal;
            this.time = time;
            this.message = message;
        }

        public boolean ok() {
            return ok;
        }

        public int hwOk() {
            return hwOk;
        }

        public int hwTotal() {
            return hwTotal;
        }

        public int swOk() {
            return swOk;
        }

        public int swTotal() {
            return swTotal;
        }

        public String time() {
            return time;
        }

        public String message() {
            return message;
        }
    }

    public static class StorageRequest {
        public Boolean storeOn;
        public Integer logKeep;
        public Integer logCheck;
        public Integer dataKeep;
        public Integer dataCheck;

        public StorageRequest() {
        }

        public Boolean storeOn() {
            return storeOn;
        }

        public Integer logKeep() {
            return logKeep;
        }

        public Integer logCheck() {
            return logCheck;
        }

        public Integer dataKeep() {
            return dataKeep;
        }

        public Integer dataCheck() {
            return dataCheck;
        }
    }

    public static class StorageResult {
        public final StorageConfig config;
        public final String message;

        public StorageResult(StorageConfig config, String message) {
            this.config = config;
            this.message = message;
        }

        public StorageConfig config() {
            return config;
        }

        public String message() {
            return message;
        }
    }

    public static class RfApplyRequest {
        public Integer ch;
        public Boolean enabled;
        public Double lo;
        public Double freqOffset;
        public Double gain;
        public Boolean cepstrum;

        public RfApplyRequest() {
        }

        public Integer ch() {
            return ch;
        }

        public Boolean enabled() {
            return enabled;
        }

        public Double lo() {
            return lo;
        }

        public Double freqOffset() {
            return freqOffset;
        }

        public Double gain() {
            return gain;
        }

        public Boolean cepstrum() {
            return cepstrum;
        }
    }

    public static class RfApplyResult {
        public final List<RfConfig> configs;
        public final String message;
        public final CommandService.CommandState command;

        public RfApplyResult(List<RfConfig> configs, String message, CommandService.CommandState command) {
            this.configs = configs;
            this.message = message;
            this.command = command;
        }

        public List<RfConfig> configs() {
            return configs;
        }

        public String message() {
            return message;
        }

        public CommandService.CommandState command() {
            return command;
        }
    }

    public List<HwGroupView> hardware() {
        Map<String, List<HwItemView>> grouped = new LinkedHashMap<>();
        Map<String, String[]> meta = new LinkedHashMap<>();
        for (DeviceHw item : hwRepository.findAllByOrderBySortOrderAsc()) {
            meta.putIfAbsent(item.getGroupKey(),
                    new String[] {item.getGroupTitle(), item.getGroupNote()});
            grouped.computeIfAbsent(item.getGroupKey(), key -> new ArrayList<>())
                    .add(new HwItemView(item.getName(), item.getIcon(), item.getStatus(), item.getSub(),
                            new MetricView(item.getMetricLabel(), item.getMetricValue()), item.getBar()));
        }
        List<HwGroupView> groups = new ArrayList<>();
        grouped.forEach((key, items) -> {
            String[] info = meta.get(key);
            groups.add(new HwGroupView(key, info[0], info[1], items));
        });
        return groups;
    }

    @Transactional
    public List<HwGroupView> powerOff(String groupKey) {
        List<DeviceHw> items = groupItems(groupKey);
        items.forEach(item -> item.setStatus("已断电"));
        hwRepository.saveAll(items);
        String title = items.get(0).getGroupTitle();
        writeStateLog(title, "硬件", "断电操作", "正常");
        logService.record("硬件状态", "WARN", title + " 已断电，设备停止工作");
        return hardware();
    }

    @Transactional
    public List<HwGroupView> restartHardware(String groupKey) {
        List<DeviceHw> items = groupItems(groupKey);
        items.forEach(item -> item.setStatus("正常"));
        hwRepository.saveAll(items);
        String title = items.get(0).getGroupTitle();
        writeStateLog(title, "硬件", "重启操作", "正常");
        logService.record("硬件状态", "INFO", title + " 重启完成，设备运行正常");
        return hardware();
    }

    private List<DeviceHw> groupItems(String groupKey) {
        List<DeviceHw> items = hwRepository.findByGroupKeyOrderBySortOrderAsc(groupKey);
        if (items.isEmpty()) {
            throw new BusinessException("硬件分组 " + groupKey + " 不存在");
        }
        return items;
    }

    public List<SwView> software() {
        return swRepository.findAllByOrderBySortOrderAsc().stream().map(this::toSwView)
                .collect(Collectors.toList());
    }

    @Transactional
    public SwView softwareAction(Long id, String action) {
        DeviceSw sw = swRepository.findById(id)
                .orElseThrow(() -> new BusinessException("软件 " + id + " 不存在"));
        String shortName = sw.getName().split(" ")[0];
        switch (action) {
            case "start":
                if (!"已停止".equals(sw.getStatus())) {
                    throw new BusinessException(sw.getName() + " 当前状态不支持启动");
                }
                sw.setStatus("运行中");
                sw.setStartTime(LocalDateTime.now());
                sw.setUptimeSeconds(0L);
                sw.setUptimeAt(LocalDateTime.now());
                swRepository.save(sw);
                writeStateLog(shortName, "软件", "启动操作", "正常");
                logService.record("软件状态", "INFO", sw.getName() + " 启动完成，运行中");
                break;
            case "stop":
                if ("已停止".equals(sw.getStatus())) {
                    throw new BusinessException(sw.getName() + " 已处于停止状态");
                }
                sw.setUptimeSeconds(currentUptime(sw));
                sw.setUptimeAt(LocalDateTime.now());
                sw.setStatus("已停止");
                swRepository.save(sw);
                writeStateLog(shortName, "软件", "终止操作", "正常");
                logService.record("软件状态", "WARN", sw.getName() + " 已终止运行");
                break;
            case "restart":
                if ("已停止".equals(sw.getStatus())) {
                    throw new BusinessException(sw.getName() + " 已停止，请先启动");
                }
                sw.setStatus("运行中");
                sw.setStartTime(LocalDateTime.now());
                sw.setUptimeSeconds(0L);
                sw.setUptimeAt(LocalDateTime.now());
                swRepository.save(sw);
                writeStateLog(shortName, "软件", "重启操作", "正常");
                logService.record("软件状态", "INFO", sw.getName() + " 重启完成，运行时长已重置");
                break;
            default:
                throw new BusinessException("不支持的操作：" + action);
        }
        return toSwView(sw);
    }

    /** 统一自检：一次性检测全部硬件与软件 */
    @Transactional
    public SelfCheckResult selfCheck() {
        List<DeviceHw> hwItems = hwRepository.findAllByOrderBySortOrderAsc();
        int hwOk = 0;
        for (DeviceHw item : hwItems) {
            item.setStatus(ThreadLocalRandom.current().nextDouble() > 0.12 ? "正常" : "告警");
            if ("正常".equals(item.getStatus())) {
                hwOk++;
            }
        }
        hwRepository.saveAll(hwItems);

        List<DeviceSw> swItems = swRepository.findAllByOrderBySortOrderAsc();
        List<DeviceSw> running = swItems.stream().filter(s -> !"已停止".equals(s.getStatus()))
                .collect(Collectors.toList());
        int swOk = 0;
        for (DeviceSw sw : running) {
            sw.setStatus(ThreadLocalRandom.current().nextDouble() > 0.08 ? "运行中" : "异常");
            if ("运行中".equals(sw.getStatus())) {
                swOk++;
            }
        }
        swRepository.saveAll(running);

        boolean ok = hwOk == hwItems.size() && swOk == running.size();
        String time = LocalDateTime.now().format(FULL);
        String message = time + " 统一自检完成：硬件 " + hwOk + "/" + hwItems.size() + " 正常，软件 "
                + swOk + "/" + running.size() + " 正常";
        writeStateLog("全系统", "系统", "统一自检", ok ? "正常" : "告警");
        logService.record("系统自检", ok ? "INFO" : "WARN", message.substring(time.length()).trim());
        return new SelfCheckResult(ok, hwOk, hwItems.size(), swOk, running.size(), time, message);
    }

    public List<StateLogView> stateLogs(int limit) {
        int size = Math.max(1, Math.min(limit, 100));
        return stateLogRepository.findByOrderByLogTimeDescIdDesc(PageRequest.of(0, size)).stream()
                .map(log -> new StateLogView(log.getLogTime().format(CLOCK),
                        log.getLogTime().format(FULL), log.getObj(), log.getType(), log.getParam(),
                        log.getResult()))
                .collect(Collectors.toList());
    }

    public StorageConfig storageConfig() {
        return storageRepository.findById(1).orElseGet(this::defaultStorageConfig);
    }

    @Transactional
    public StorageResult applyStorage(StorageRequest request) {
        StorageConfig config = storageConfig();
        config.setId(1);
        config.setStoreOn(request.storeOn() == null ? config.getStoreOn() : request.storeOn());
        if (request.logKeep() != null) {
            config.setLogKeep(Math.max(1, request.logKeep()));
        }
        if (request.logCheck() != null) {
            config.setLogCheck(Math.max(1, request.logCheck()));
        }
        if (request.dataKeep() != null) {
            config.setDataKeep(Math.max(1, request.dataKeep()));
        }
        if (request.dataCheck() != null) {
            config.setDataCheck(Math.max(1, request.dataCheck()));
        }
        config.setUpdatedAt(LocalDateTime.now());
        StorageConfig saved = storageRepository.save(config);
        String message = "数据存储配置已应用：日志保留 " + saved.getLogKeep() + " 天 / 检查周期 "
                + saved.getLogCheck() + " 分，系统数据保留 " + saved.getDataKeep() + " 天 / 检查周期 "
                + saved.getDataCheck() + " 分";
        logService.record("数据管理", "INFO", message);
        commandService.dispatch("数据存储配置");
        return new StorageResult(saved, message);
    }

    @Transactional
    public StorageResult resetStorage() {
        StorageConfig config = defaultStorageConfig();
        config.setId(1);
        config.setUpdatedAt(LocalDateTime.now());
        StorageConfig saved = storageRepository.save(config);
        String message = "数据存储参数已恢复为默认值";
        logService.record("数据管理", "INFO", message);
        return new StorageResult(saved, message);
    }

    private StorageConfig defaultStorageConfig() {
        StorageConfig config = new StorageConfig();
        config.setId(1);
        config.setStoreOn(true);
        config.setLogKeep(30);
        config.setLogCheck(1440);
        config.setDataKeep(3);
        config.setDataCheck(1440);
        return config;
    }

    public List<RfConfig> rfConfigs() {
        return rfRepository.findAllByOrderByChAsc();
    }

    @Transactional
    public RfApplyResult applyRf(List<RfApplyRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            throw new BusinessException("射频配置不能为空");
        }
        List<RfConfig> saved = new ArrayList<>();
        for (RfApplyRequest request : requests) {
            RfConfig config = rfRepository.findById(request.ch() == null ? -1 : request.ch())
                    .orElseThrow(() -> new BusinessException("射频通道 " + request.ch() + " 不存在"));
            config.setEnabled(Boolean.TRUE.equals(request.enabled()));
            if (request.lo() != null) {
                config.setLo(request.lo());
            }
            if (request.freqOffset() != null) {
                config.setFreqOffset(request.freqOffset());
            }
            if (request.gain() != null) {
                config.setGain(request.gain());
            }
            config.setCepstrum(Boolean.TRUE.equals(request.cepstrum()));
            saved.add(rfRepository.save(config));
        }
        List<RfConfig> enabled = saved.stream().filter(RfConfig::getEnabled).collect(Collectors.toList());
        String detail = enabled.isEmpty()
                ? "无启用通道"
                : enabled.stream()
                        .map(c -> "通道" + c.getCh() + " 本振 " + formatNumber(c.getLo()) + " MHz / 频偏 "
                                + formatNumber(c.getFreqOffset()) + " Hz / 增益 "
                                + formatNumber(c.getGain()) + " dB / 倒谱 " + (Boolean.TRUE.equals(c.getCepstrum()) ? "开" : "关"))
                        .reduce((a, b) -> a + "，" + b)
                        .orElse("无启用通道");
        String message = "射频配置已应用：" + detail;
        logService.record("射频配置", "INFO", message);
        CommandService.CommandState command = commandService.dispatch("射频配置（" + enabled.size() + " 路）");
        return new RfApplyResult(saved, message, command);
    }

    @Transactional
    public List<RfConfig> resetRf() {
        List<RfConfig> configs = rfRepository.findAllByOrderByChAsc();
        for (RfConfig config : configs) {
            config.setEnabled(true);
            config.setLo(2450.0);
            config.setFreqOffset(0.0);
            config.setGain(0.0);
            config.setCepstrum(false);
        }
        List<RfConfig> saved = rfRepository.saveAll(configs);
        logService.record("射频配置", "INFO", "射频配置已恢复为默认：本振 2450 MHz，频偏 0 Hz，增益 0 dB，倒谱全部关闭");
        return saved;
    }

    private String formatNumber(Double value) {
        if (value == null) {
            return "0";
        }
        if (value == Math.rint(value)) {
            return String.valueOf(value.longValue());
        }
        return String.valueOf(value);
    }

    private long currentUptime(DeviceSw sw) {
        long uptime = sw.getUptimeSeconds() == null ? 0L : sw.getUptimeSeconds();
        if ("运行中".equals(sw.getStatus()) && sw.getUptimeAt() != null) {
            uptime += Math.max(0, Duration.between(sw.getUptimeAt(), LocalDateTime.now()).getSeconds());
        }
        return uptime;
    }

    private SwView toSwView(DeviceSw sw) {
        long uptime = currentUptime(sw);
        return new SwView(sw.getId(), sw.getName(), sw.getStatus(),
                sw.getStartTime() == null ? null : sw.getStartTime().format(FULL),
                uptime, formatDuration(uptime), sw.getCpu(), sw.getMem());
    }

    private String formatDuration(long seconds) {
        long days = seconds / 86400;
        long hours = seconds % 86400 / 3600;
        long minutes = seconds % 3600 / 60;
        long secs = seconds % 60;
        return String.format("%d天 %02d:%02d:%02d", days, hours, minutes, secs);
    }

    private void writeStateLog(String obj, String type, String param, String result) {
        StateLog log = new StateLog();
        log.setLogTime(LocalDateTime.now());
        log.setObj(obj);
        log.setType(type);
        log.setParam(param);
        log.setResult(result);
        stateLogRepository.save(log);
    }
}
