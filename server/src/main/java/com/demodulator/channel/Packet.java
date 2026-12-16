package com.demodulator.channel;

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
 * 阅报查询 / 历史阅报报文
 */
@Entity
@Table(name = "packet")
public class Packet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonProperty("time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Column(name = "packet_time", nullable = false)
    private LocalDateTime packetTime;

    @Column(name = "freq")
    private Long freq;

    @Column(name = "name", length = 64)
    private String name;

    @Column(name = "app", length = 32)
    private String app;

    @Column(name = "term_port", length = 16)
    private String termPort;

    @Column(name = "dst_mac", length = 32)
    private String dstMac;

    @Column(name = "dst_ip", length = 48)
    private String dstIp;

    @Column(name = "dst_port", length = 16)
    private String dstPort;

    @Column(name = "trans", length = 16)
    private String trans;

    @Column(name = "src_mac", length = 32)
    private String srcMac;

    @Column(name = "src_ip", length = 48)
    private String srcIp;

    @Column(name = "src_port", length = 16)
    private String srcPort;

    @Column(name = "modem", length = 32)
    private String modem;

    @Column(name = "term_id", length = 32)
    private String termId;

    /** ESP 表示 IPsec 加密报文，其余为明文协议 */
    @Column(name = "proto", length = 16)
    private String proto;

    /** ESP 封装模式：隧道 / 传输 */
    @JsonProperty("mode")
    @Column(name = "esp_mode", length = 16)
    private String mode;

    @Column(name = "spi", length = 32)
    private String spi;

    @Column(name = "seq")
    private Long seq;

    @Column(name = "payload_len")
    private Integer payloadLen;

    @Column(name = "ike", length = 32)
    private String ike;

    @Column(name = "anomaly", length = 32)
    private String anomaly;

    /** true：历史阅报数据；false：实时阅报数据 */
    @Column(name = "history", nullable = false)
    private Boolean history = false;

    /** true：已接收未解析（解析结果由 /ws/parse 回填） */
    @Column(name = "parsing", nullable = false)
    private Boolean parsing = false;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDateTime getPacketTime() {
        return packetTime;
    }

    public void setPacketTime(LocalDateTime packetTime) {
        this.packetTime = packetTime;
    }

    public Long getFreq() {
        return freq;
    }

    public void setFreq(Long freq) {
        this.freq = freq;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getApp() {
        return app;
    }

    public void setApp(String app) {
        this.app = app;
    }

    public String getTermPort() {
        return termPort;
    }

    public void setTermPort(String termPort) {
        this.termPort = termPort;
    }

    public String getDstMac() {
        return dstMac;
    }

    public void setDstMac(String dstMac) {
        this.dstMac = dstMac;
    }

    public String getDstIp() {
        return dstIp;
    }

    public void setDstIp(String dstIp) {
        this.dstIp = dstIp;
    }

    public String getDstPort() {
        return dstPort;
    }

    public void setDstPort(String dstPort) {
        this.dstPort = dstPort;
    }

    public String getTrans() {
        return trans;
    }

    public void setTrans(String trans) {
        this.trans = trans;
    }

    public String getSrcMac() {
        return srcMac;
    }

    public void setSrcMac(String srcMac) {
        this.srcMac = srcMac;
    }

    public String getSrcIp() {
        return srcIp;
    }

    public void setSrcIp(String srcIp) {
        this.srcIp = srcIp;
    }

    public String getSrcPort() {
        return srcPort;
    }

    public void setSrcPort(String srcPort) {
        this.srcPort = srcPort;
    }

    public String getModem() {
        return modem;
    }

    public void setModem(String modem) {
        this.modem = modem;
    }

    public String getTermId() {
        return termId;
    }

    public void setTermId(String termId) {
        this.termId = termId;
    }

    public String getProto() {
        return proto;
    }

    public void setProto(String proto) {
        this.proto = proto;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public String getSpi() {
        return spi;
    }

    public void setSpi(String spi) {
        this.spi = spi;
    }

    public Long getSeq() {
        return seq;
    }

    public void setSeq(Long seq) {
        this.seq = seq;
    }

    public Integer getPayloadLen() {
        return payloadLen;
    }

    public void setPayloadLen(Integer payloadLen) {
        this.payloadLen = payloadLen;
    }

    public String getIke() {
        return ike;
    }

    public void setIke(String ike) {
        this.ike = ike;
    }

    public String getAnomaly() {
        return anomaly;
    }

    public void setAnomaly(String anomaly) {
        this.anomaly = anomaly;
    }

    public Boolean getHistory() {
        return history;
    }

    public void setHistory(Boolean history) {
        this.history = history;
    }

    public Boolean getParsing() {
        return parsing;
    }

    public void setParsing(Boolean parsing) {
        this.parsing = parsing;
    }
}
