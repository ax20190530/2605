package com.demodulator.command;

import com.demodulator.link.LinkRegistry;
import com.demodulator.log.LogService;
import org.springframework.stereotype.Service;

/**
 * 配置指令下发：对应前端 markCommand 语义，
 * 返回 state=ok 并写入操作日志（type=配置下发）。
 */
@Service
public class CommandService {

    private final LinkRegistry linkRegistry;
    private final LogService logService;

    public CommandService(LinkRegistry linkRegistry, LogService logService) {
        this.linkRegistry = linkRegistry;
        this.logService = logService;
    }

    /** state：idle / sending / ok / error */
    public static class CommandState {
        public final String state;
        public final String message;
        public final String last;

        public CommandState(String state, String message, String last) {
            this.state = state;
            this.message = message;
            this.last = last;
        }

        public String state() {
            return state;
        }

        public String message() {
            return message;
        }

        public String last() {
            return last;
        }
    }

    public CommandState dispatch(String summary, String level) {
        linkRegistry.command("sending", summary + " 下发中");
        String message = summary + " 下发成功";
        linkRegistry.command("ok", message);
        logService.record("配置下发", level == null ? "INFO" : level, message);
        return new CommandState("ok", message, linkRegistry.commandLast());
    }

    public CommandState dispatch(String summary) {
        return dispatch(summary, "INFO");
    }
}
