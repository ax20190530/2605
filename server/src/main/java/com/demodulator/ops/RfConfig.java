package com.demodulator.ops;

import com.fasterxml.jackson.annotation.JsonProperty;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * AD配置：本振、频偏、增益、倒谱按 8 个通道独立配置
 */
@Entity
@Table(name = "rf_config")
public class RfConfig {

    @Id
    @Column(name = "ch")
    private Integer ch;

    @Column(name = "enabled", nullable = false)
    private Boolean enabled = true;

    /** 本振 MHz */
    @JsonProperty("lo")
    @Column(name = "lo_freq", nullable = false)
    private Double lo;

    /** 频偏 Hz */
    @JsonProperty("freqOffset")
    @Column(name = "freq_offset", nullable = false)
    private Double freqOffset = 0.0;

    @Column(name = "gain", nullable = false)
    private Double gain = 0.0;

    @Column(name = "cepstrum", nullable = false)
    private Boolean cepstrum = false;

    public Integer getCh() {
        return ch;
    }

    public void setCh(Integer ch) {
        this.ch = ch;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public Double getLo() {
        return lo;
    }

    public void setLo(Double lo) {
        this.lo = lo;
    }

    public Double getFreqOffset() {
        return freqOffset;
    }

    public void setFreqOffset(Double freqOffset) {
        this.freqOffset = freqOffset;
    }

    public Double getGain() {
        return gain;
    }

    public void setGain(Double gain) {
        this.gain = gain;
    }

    public Boolean getCepstrum() {
        return cepstrum;
    }

    public void setCepstrum(Boolean cepstrum) {
        this.cepstrum = cepstrum;
    }
}
