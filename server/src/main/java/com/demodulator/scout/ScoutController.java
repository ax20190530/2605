package com.demodulator.scout;

import com.demodulator.common.PageResult;
import com.demodulator.common.Result;
import com.demodulator.link.LinkRegistry;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 侦察底数管理接口
 */
@RestController
@RequestMapping("/api/scout")
public class ScoutController {

    private final ScoutService scoutService;
    private final LinkRegistry linkRegistry;

    public ScoutController(ScoutService scoutService, LinkRegistry linkRegistry) {
        this.scoutService = scoutService;
        this.linkRegistry = linkRegistry;
    }

    /** 分页查询（非实时）：每次调用对应一次底数查询链路交互 */
    @GetMapping("/records")
    public Result<PageResult<ScoutRecord>> page(@RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "10") int size,
                                                @RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) String listType) {
        linkRegistry.touch("scout");
        return Result.ok(scoutService.page(page, size, keyword, listType));
    }

    @GetMapping("/records/{id}")
    public Result<ScoutRecord> detail(@PathVariable Long id) {
        return Result.ok(scoutService.get(id));
    }

    @PostMapping("/records")
    public Result<ScoutRecord> create(@RequestBody ScoutService.ScoutRequest request) {
        return Result.ok(scoutService.create(request));
    }

    @PutMapping("/records/{id}")
    public Result<ScoutRecord> update(@PathVariable Long id, @RequestBody ScoutService.ScoutRequest request) {
        return Result.ok(scoutService.update(id, request));
    }

    @DeleteMapping("/records/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        scoutService.delete(id);
        return Result.ok();
    }

    /** 红 / 白名单标记，type=red|white|none */
    @PutMapping("/records/{id}/list")
    public Result<ScoutRecord> markList(@PathVariable Long id,
                                        @RequestBody ScoutService.ListRequest request) {
        return Result.ok(scoutService.markList(id, request.type()));
    }

    /** 移出名单 */
    @DeleteMapping("/records/{id}/list")
    public Result<ScoutRecord> clearList(@PathVariable Long id) {
        return Result.ok(scoutService.markList(id, "none"));
    }

    /** 一键控守 */
    @PostMapping("/records/{id}/guard")
    public Result<ScoutService.GuardResult> guard(@PathVariable Long id) {
        return Result.ok(scoutService.guard(id));
    }

    @GetMapping("/lists")
    public Result<Map<String, Object>> lists() {
        return Result.ok(scoutService.listOverview());
    }

    @GetMapping("/stats")
    public Result<ScoutService.Stats> stats() {
        return Result.ok(scoutService.stats());
    }

    @GetMapping("/lists/{type}")
    public Result<List<ScoutRecord>> listsByType(@PathVariable String type) {
        return Result.ok(scoutService.lists(type));
    }
}
