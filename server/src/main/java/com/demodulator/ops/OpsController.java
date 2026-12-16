package com.demodulator.ops;

import com.demodulator.common.Result;
import com.demodulator.link.LinkRegistry;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 运维运控接口：设备监控、统一自检、数据管理配置、服务器状态日志
 */
@RestController
@RequestMapping("/api/ops")
public class OpsController {

    private final OpsService opsService;
    private final LinkRegistry linkRegistry;

    public OpsController(OpsService opsService, LinkRegistry linkRegistry) {
        this.opsService = opsService;
        this.linkRegistry = linkRegistry;
    }

    @GetMapping("/hardware")
    public Result<List<OpsService.HwGroupView>> hardware() {
        return Result.ok(opsService.hardware());
    }

    @PostMapping("/hardware/{groupKey}/power-off")
    public Result<List<OpsService.HwGroupView>> powerOff(@PathVariable String groupKey) {
        return Result.ok(opsService.powerOff(groupKey));
    }

    @PostMapping("/hardware/{groupKey}/restart")
    public Result<List<OpsService.HwGroupView>> restartHardware(@PathVariable String groupKey) {
        return Result.ok(opsService.restartHardware(groupKey));
    }

    @GetMapping("/software")
    public Result<List<OpsService.SwView>> software() {
        return Result.ok(opsService.software());
    }

    @PostMapping("/software/{id}/start")
    public Result<OpsService.SwView> startSoftware(@PathVariable Long id) {
        return Result.ok(opsService.softwareAction(id, "start"));
    }

    @PostMapping("/software/{id}/stop")
    public Result<OpsService.SwView> stopSoftware(@PathVariable Long id) {
        return Result.ok(opsService.softwareAction(id, "stop"));
    }

    @PostMapping("/software/{id}/restart")
    public Result<OpsService.SwView> restartSoftware(@PathVariable Long id) {
        return Result.ok(opsService.softwareAction(id, "restart"));
    }

    @PostMapping("/self-check")
    public Result<OpsService.SelfCheckResult> selfCheck() {
        return Result.ok(opsService.selfCheck());
    }

    @GetMapping("/state-logs")
    public Result<List<OpsService.StateLogView>> stateLogs(@RequestParam(defaultValue = "50") int limit) {
        return Result.ok(opsService.stateLogs(limit));
    }

    @GetMapping("/storage-config")
    public Result<StorageConfig> storageConfig() {
        return Result.ok(opsService.storageConfig());
    }

    @PutMapping("/storage-config")
    public Result<OpsService.StorageResult> applyStorage(@RequestBody OpsService.StorageRequest request) {
        return Result.ok(opsService.applyStorage(request));
    }

    @PostMapping("/storage-config/reset")
    public Result<OpsService.StorageResult> resetStorage() {
        return Result.ok(opsService.resetStorage());
    }

    @GetMapping("/rf-config")
    public Result<List<RfConfig>> rfConfigs() {
        return Result.ok(opsService.rfConfigs());
    }

    @PutMapping("/rf-config")
    public Result<OpsService.RfApplyResult> applyRf(@RequestBody List<OpsService.RfApplyRequest> requests) {
        linkRegistry.touch("command");
        return Result.ok(opsService.applyRf(requests));
    }

    @PostMapping("/rf-config/reset")
    public Result<List<RfConfig>> resetRf() {
        return Result.ok(opsService.resetRf());
    }
}
