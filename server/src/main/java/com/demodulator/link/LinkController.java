package com.demodulator.link;

import com.demodulator.common.Result;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 链路状态接口
 */
@RestController
@RequestMapping("/api/links")
public class LinkController {

    private final LinkRegistry linkRegistry;

    public LinkController(LinkRegistry linkRegistry) {
        this.linkRegistry = linkRegistry;
    }

    @GetMapping
    public Result<List<LinkRegistry.LinkView>> list() {
        return Result.ok(linkRegistry.list());
    }

    @GetMapping("/{key}")
    public Result<LinkRegistry.LinkView> one(@PathVariable String key) {
        return Result.ok(linkRegistry.one(key));
    }
}
