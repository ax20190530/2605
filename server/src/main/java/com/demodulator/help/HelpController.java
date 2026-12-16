package com.demodulator.help;

import com.demodulator.common.Result;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 帮助中心接口
 */
@RestController
@RequestMapping("/api/help")
public class HelpController {

    private final HelpService helpService;

    public HelpController(HelpService helpService) {
        this.helpService = helpService;
    }

    @GetMapping("/docs")
    public Result<HelpService.HelpDocsView> docs() {
        return Result.ok(helpService.docs());
    }

    @GetMapping("/docs/{key}")
    public Result<HelpService.HelpDocView> doc(@PathVariable String key) {
        return Result.ok(helpService.docView(key));
    }

    @PutMapping("/docs/{key}")
    public Result<HelpService.HelpDocView> save(@PathVariable String key,
                                                @RequestBody HelpService.SaveRequest request) {
        return Result.ok(helpService.save(key, request.content()));
    }

    @PostMapping("/docs/{key}/reset")
    public Result<HelpService.HelpDocView> reset(@PathVariable String key) {
        return Result.ok(helpService.reset(key));
    }

    @GetMapping("/tabs")
    public Result<Map<String, String>> tabs() {
        return Result.ok(helpService.titles());
    }
}
