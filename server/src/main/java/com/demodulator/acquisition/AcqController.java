package com.demodulator.acquisition;

import com.demodulator.common.Result;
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
 * 采集配置接口
 */
@RestController
@RequestMapping("/api/acquisition")
public class AcqController {

    private final AcqService acqService;

    public AcqController(AcqService acqService) {
        this.acqService = acqService;
    }

    @GetMapping("/config")
    public Result<List<AcqService.AcqConfigView>> configs() {
        return Result.ok(acqService.configs());
    }

    @GetMapping("/config/{uid}")
    public Result<AcqService.AcqConfigView> config(@PathVariable int uid) {
        return Result.ok(acqService.config(uid));
    }

    @PutMapping("/config/{uid}")
    public Result<AcqService.AcqConfigView> update(@PathVariable int uid,
                                                   @RequestBody AcqService.AcqConfigRequest request) {
        return Result.ok(acqService.update(uid, request));
    }

    @PostMapping("/config/{uid}/start")
    public Result<AcqService.AcqActionView> start(@PathVariable int uid) {
        return Result.ok(acqService.start(uid));
    }

    @PostMapping("/config/{uid}/stop")
    public Result<AcqService.AcqActionView> stop(@PathVariable int uid) {
        return Result.ok(acqService.stop(uid));
    }

    @GetMapping("/tasks")
    public Result<List<AcqService.AcqTaskView>> tasks() {
        return Result.ok(acqService.tasks());
    }

    @GetMapping("/logs")
    public Result<List<AcqService.AcqLogEntry>> logs(@RequestParam(defaultValue = "40") int limit) {
        return Result.ok(acqService.logs(limit));
    }
}
