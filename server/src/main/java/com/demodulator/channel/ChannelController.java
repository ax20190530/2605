package com.demodulator.channel;

import com.demodulator.common.Result;
import com.demodulator.link.LinkRegistry;
import com.demodulator.log.LogService;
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
 * 通道控守接口：通道列表、实时通道数据、通道参数配置、关闭通道、通道实时日志
 */
@RestController
@RequestMapping("/api/channels")
public class ChannelController {

    private final ChannelService channelService;
    private final LinkRegistry linkRegistry;

    public ChannelController(ChannelService channelService, LinkRegistry linkRegistry) {
        this.channelService = channelService;
        this.linkRegistry = linkRegistry;
    }

    @GetMapping
    public Result<List<Channel>> list() {
        linkRegistry.touch("channel");
        return Result.ok(channelService.list());
    }

    @GetMapping("/{ch}")
    public Result<Channel> detail(@PathVariable int ch) {
        return Result.ok(channelService.get(ch));
    }

    @PutMapping("/{ch}")
    public Result<Channel> update(@PathVariable int ch,
                                  @RequestBody ChannelService.ChannelUpdateRequest request) {
        return Result.ok(channelService.update(ch, request));
    }

    @PostMapping("/{ch}/close")
    public Result<Channel> close(@PathVariable int ch) {
        return Result.ok(channelService.close(ch));
    }

    /** 实时通道数据（TCP 通道数据帧快照，每次调用刷新帧计数与频偏） */
    @GetMapping("/data")
    public Result<List<Channel>> data() {
        linkRegistry.touch("channel");
        return Result.ok(channelService.tick());
    }

    /** 通道实时日志：只返回接口调用产生的日志 */
    @GetMapping("/logs")
    public Result<List<LogService.LogEntry>> logs(@RequestParam(defaultValue = "60") int limit) {
        return Result.ok(channelService.logs(limit));
    }
}
