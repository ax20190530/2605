package com.demodulator.scout;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.LocalDateTime;

/**
 * 侦察底数记录（支持红 / 白名单标记）
 */
@Entity
@Table(name = "scout_record")
public class ScoutRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonProperty("time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Column(name = "record_time", nullable = false)
    private LocalDateTime recordTime;

    @Column(name = "freq", nullable = false)
    private Long freq;

    @Column(name = "bw", nullable = false)
    private Long bw;

    @Column(name = "sym", nullable = false)
    private Integer sym;

    @Column(name = "carrier", length = 32)
    private String carrier;

    @Column(name = "spec", length = 32)
    private String spec;

    @JsonProperty("frame")
    @Column(name = "frame_type", length = 32)
    private String frame;

    @Column(name = "snr", nullable = false)
    private Double snr;

    @JsonProperty("level")
    @Column(name = "level_dbm", nullable = false)
    private Integer level;

    @Column(name = "rf", nullable = false)
    private Integer rf;

    /** 等待 / 识别中 / 已识别 */
    @Column(name = "status", nullable = false, length = 16)
    private String status;

    @Column(name = "note", length = 255)
    private String note;

    /** red / white / null */
    @Column(name = "list_type", length = 16)
    private String listType;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDateTime getRecordTime() {
        return recordTime;
    }

    public void setRecordTime(LocalDateTime recordTime) {
        this.recordTime = recordTime;
    }

    public Long getFreq() {
        return freq;
    }

    public void setFreq(Long freq) {
        this.freq = freq;
    }

    public Long getBw() {
        return bw;
    }

    public void setBw(Long bw) {
        this.bw = bw;
    }

    public Integer getSym() {
        return sym;
    }

    public void setSym(Integer sym) {
        this.sym = sym;
    }

    public String getCarrier() {
        return carrier;
    }

    public void setCarrier(String carrier) {
        this.carrier = carrier;
    }

    public String getSpec() {
        return spec;
    }

    public void setSpec(String spec) {
        this.spec = spec;
    }

    public String getFrame() {
        return frame;
    }

    public void setFrame(String frame) {
        this.frame = frame;
    }

    public Double getSnr() {
        return snr;
    }

    public void setSnr(Double snr) {
        this.snr = snr;
    }

    public Integer getLevel() {
        return level;
    }

    public void setLevel(Integer level) {
        this.level = level;
    }

    public Integer getRf() {
        return rf;
    }

    public void setRf(Integer rf) {
        this.rf = rf;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public String getListType() {
        return listType;
    }

    public void setListType(String listType) {
        this.listType = listType;
    }
}
