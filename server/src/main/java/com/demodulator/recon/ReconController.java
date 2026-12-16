package com.demodulator.recon;

import com.demodulator.common.Result;
import com.demodulator.link.LinkRegistry;
import com.demodulator.log.LogService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 自动侦察：频谱与侦察结果列表、自动侦察日志、通道频段配置
 */
@RestController
@RequestMapping("/api/recon")
public class ReconController {

    private final ReconService reconService;
    private final LinkRegistry linkRegistry;

    public ReconController(ReconService reconService, LinkRegistry linkRegistry) {
        this.reconService = reconService;
        this.linkRegistry = linkRegistry;
    }

    @GetMapping("/signals")
    public Result<List<ReconSignal>> signals(@RequestParam(required = false) Integer rf) {
        linkRegistry.touch("scout");
        return Result.ok(reconService.signals(rf));
    }

    @GetMapping("/signals/rf/{rf}")
    public Result<List<ReconSignal>> signalsByRf(@PathVariable Integer rf) {
        linkRegistry.touch("scout");
        return Result.ok(reconService.signals(rf));
    }

    @GetMapping("/spectrum")
    public Result<ReconService.SpectrumView> spectrum(@RequestParam(required = false, defaultValue = "1") Integer rf) {
        linkRegistry.touch("channel");
        return Result.ok(reconService.spectrum(rf));
    }

    @GetMapping("/logs")
    public Result<List<LogService.LogEntry>> logs(@RequestParam(defaultValue = "60") int limit) {
        return Result.ok(reconService.logs(limit));
    }

    @GetMapping("/bands")
    public Result<List<ReconBand>> bands() {
        return Result.ok(reconService.bands());
    }

    @PutMapping("/bands")
    public Result<ReconService.BandSaveResult> saveBands(@RequestBody List<ReconService.BandRequest> requests) {
        return Result.ok(reconService.saveBands(requests));
    }
}
