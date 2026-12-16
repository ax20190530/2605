package com.demodulator.recon;

import com.fasterxml.jackson.annotation.JsonProperty;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * 通道频段配置（8 路射频通道的侦察频段与侦察模式）
 */
@Entity
@Table(name = "recon_band")
public class ReconBand {

    @Id
    private Integer id;

    @Column(name = "enabled", nullable = false)
    private Boolean enabled = true;

    /** 单位 MHz */
    @JsonProperty("start")
    @Column(name = "start_freq", nullable = false)
    private Double startFreq;

    @JsonProperty("end")
    @Column(name = "end_freq", nullable = false)
    private Double endFreq;

    /** 单次 / 轮询 */
    @Column(name = "mode", nullable = false, length = 16)
    private String mode = "单次";

    @Column(name = "start_unit", nullable = false, length = 8)
    private String startUnit = "kHz";

    @Column(name = "end_unit", nullable = false, length = 8)
    private String endUnit = "kHz";

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public Double getStartFreq() {
        return startFreq;
    }

    public void setStartFreq(Double startFreq) {
        this.startFreq = startFreq;
    }

    public Double getEndFreq() {
        return endFreq;
    }

    public void setEndFreq(Double endFreq) {
        this.endFreq = endFreq;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public String getStartUnit() {
        return startUnit;
    }

    public void setStartUnit(String startUnit) {
        this.startUnit = startUnit;
    }

    public String getEndUnit() {
        return endUnit;
    }

    public void setEndUnit(String endUnit) {
        this.endUnit = endUnit;
    }
}
