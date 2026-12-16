package com.demodulator.command;

import com.demodulator.common.BusinessException;
import com.demodulator.common.Result;
import javax.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 配置指令下发接口（通用）
 */
@RestController
@RequestMapping("/api/command")
public class CommandController {

    private final CommandService commandService;

    public CommandController(CommandService commandService) {
        this.commandService = commandService;
    }

    public static class DispatchRequest {
        @NotBlank(message = "下发摘要不能为空")
        public String summary;
        public String level;

        public DispatchRequest() {
        }

        public String summary() {
            return summary;
        }

        public String level() {
            return level;
        }
    }

    @PostMapping("/dispatch")
    public Result<CommandService.CommandState> dispatch(@RequestBody DispatchRequest request) {
        if (request.summary() == null || request.summary().trim().isEmpty()) {
            throw new BusinessException("下发摘要不能为空");
        }
        return Result.ok(commandService.dispatch(request.summary().trim(), request.level()));
    }
}
