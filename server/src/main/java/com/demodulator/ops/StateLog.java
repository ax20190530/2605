package com.demodulator.ops;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.LocalDateTime;

/**
 * 服务器状态日志（硬件 / 软件状态记录）
 */
@Entity
@Table(name = "state_log")
public class StateLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "log_time", nullable = false)
    private LocalDateTime logTime;

    @Column(name = "obj", nullable = false, length = 32)
    private String obj;

    @Column(name = "type", nullable = false, length = 16)
    private String type;

    @Column(name = "param", nullable = false, length = 128)
    private String param;

    /** 正常 / 告警 / 异常 */
    @Column(name = "result", nullable = false, length = 16)
    private String result;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDateTime getLogTime() {
        return logTime;
    }

    public void setLogTime(LocalDateTime logTime) {
        this.logTime = logTime;
    }

    public String getObj() {
        return obj;
    }

    public void setObj(String obj) {
        this.obj = obj;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getParam() {
        return param;
    }

    public void setParam(String param) {
        this.param = param;
    }

    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }
}
