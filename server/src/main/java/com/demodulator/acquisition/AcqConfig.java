package com.demodulator.acquisition;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.LocalDateTime;

/**
 * 采集通道配置（AD / DDC / 解调 / 译码采集 + 24 路通道绑定 + 存储配置）
 */
@Entity
@Table(name = "acq_config")
public class AcqConfig {

    @Id
    @Column(name = "uid")
    private Integer uid;

    @Column(name = "no", nullable = false)
    private Integer no;

    @Column(name = "ad", nullable = false)
    private Boolean ad = false;

    @Column(name = "ddc", nullable = false)
    private Boolean ddc = false;

    @Column(name = "demod", nullable = false)
    private Boolean demod = false;

    @Column(name = "decode", nullable = false)
    private Boolean decode = false;

    @Column(name = "source", length = 32)
    private String source = "AD通道1";

    /** 单位 MHz */
    @Column(name = "center")
    private Double center;

    /** 单位 MHz */
    @Column(name = "bandwidth")
    private Double bandwidth;

    /** 单位 MHz，= 带宽 × 2.5 */
    @Column(name = "sample_rate")
    private Double sampleRate;

    @Column(name = "gain")
    private Integer gain = 1;

    @Column(name = "path", length = 255)
    private String path;

    @Column(name = "filename", length = 128)
    private String filename;

    /** 已绑定通道号，逗号分隔，例如 1,2,3 */
    @Column(name = "bind_channels", length = 256)
    private String bindChannels;

    @Column(name = "running", nullable = false)
    private Boolean running = false;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public Integer getUid() {
        return uid;
    }

    public void setUid(Integer uid) {
        this.uid = uid;
    }

    public Integer getNo() {
        return no;
    }

    public void setNo(Integer no) {
        this.no = no;
    }

    public Boolean getAd() {
        return ad;
    }

    public void setAd(Boolean ad) {
        this.ad = ad;
    }

    public Boolean getDdc() {
        return ddc;
    }

    public void setDdc(Boolean ddc) {
        this.ddc = ddc;
    }

    public Boolean getDemod() {
        return demod;
    }

    public void setDemod(Boolean demod) {
        this.demod = demod;
    }

    public Boolean getDecode() {
        return decode;
    }

    public void setDecode(Boolean decode) {
        this.decode = decode;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public Double getCenter() {
        return center;
    }

    public void setCenter(Double center) {
        this.center = center;
    }

    public Double getBandwidth() {
        return bandwidth;
    }

    public void setBandwidth(Double bandwidth) {
        this.bandwidth = bandwidth;
    }

    public Double getSampleRate() {
        return sampleRate;
    }

    public void setSampleRate(Double sampleRate) {
        this.sampleRate = sampleRate;
    }

    public Integer getGain() {
        return gain;
    }

    public void setGain(Integer gain) {
        this.gain = gain;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public String getFilename() {
        return filename;
    }

    public void setFilename(String filename) {
        this.filename = filename;
    }

    public String getBindChannels() {
        return bindChannels;
    }

    public void setBindChannels(String bindChannels) {
        this.bindChannels = bindChannels;
    }

    public Boolean getRunning() {
        return running;
    }

    public void setRunning(Boolean running) {
        this.running = running;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
