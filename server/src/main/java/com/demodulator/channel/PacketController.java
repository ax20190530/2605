package com.demodulator.channel;

import com.demodulator.common.PageResult;
import com.demodulator.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 阅报查询：实时阅报 / 历史阅报（分页）、TCP 收报、WS 解析回填
 */
@RestController
@RequestMapping("/api/packets")
public class PacketController {

    private final PacketService packetService;

    public PacketController(PacketService packetService) {
        this.packetService = packetService;
    }

    @GetMapping
    public Result<PageResult<Packet>> query(@RequestParam(defaultValue = "live") String mode,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) String startDate,
                                            @RequestParam(required = false) String endDate,
                                            @RequestParam(required = false) String proto,
                                            @RequestParam(required = false) String anomaly,
                                            @RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(packetService.query(mode, keyword, startDate, endDate, proto, anomaly, page, size));
    }

    @GetMapping("/summary")
    public Result<PacketService.PacketSummary> summary(@RequestParam(defaultValue = "live") String mode) {
        return Result.ok(packetService.summary(mode));
    }

    @GetMapping("/{id}")
    public Result<Packet> detail(@PathVariable Long id) {
        return Result.ok(packetService.get(id));
    }

    /** 第一阶段：TCP 通道收报入库（解析中） */
    @PostMapping("/receive")
    public Result<Packet> receive(@RequestBody(required = false) PacketService.ReceiveRequest request) {
        return Result.ok(packetService.receive(request));
    }

    /** 第二阶段：解析回填并推送 /ws/parse */
    @PostMapping("/{id}/parse")
    public Result<Packet> parse(@PathVariable Long id) {
        return Result.ok(packetService.parse(id));
    }
}
