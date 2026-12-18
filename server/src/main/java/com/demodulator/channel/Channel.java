package com.demodulator.channel;

import com.fasterxml.jackson.annotation.JsonProperty;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * 控守通道（24 路：2 路高速、22 路低速）
 */
@Entity
@Table(name = "channel")
public class Channel {

    @Id
    @Column(name = "ch")
    private Integer ch;

    /** 高速 / 低速 */
    @Column(name = "channel_type", nullable = false, length = 16)
    private String type;

    @Column(name = "freq")
    private Long freq;

    @JsonProperty("sRate")
    @Column(name = "s_rate")
    private Long sRate;

    @Column(name = "bit_rate")
    private Long bitRate;

    @Column(name = "code_rate", length = 16)
    private String codeRate;

    @Column(name = "ber", length = 16)
    private String ber;

    @Column(name = "fer", length = 16)
    private String fer;

    @Column(name = "gain")
    private Integer gain;

    @Column(name = "frames")
    private Long frames;

    @Column(name = "crc", length = 16)
    private String crc;

    @Column(name = "freq_offset", length = 16)
    private String offset;

    @Column(name = "rf", length = 8)
    private String rf;

    @Column(name = "embed", length = 8)
    private String embed;

    @Column(name = "transec", length = 8)
    private String transec;

    /** 明 / 密 / - */
    @Column(name = "sec_state", length = 8)
    private String secState;

    @Column(name = "reserved_note", length = 16)
    private String reserved;

    @Column(name = "demod")
    private Boolean demod = false;

    @Column(name = "decode")
    private Boolean decode = false;

    /** 以下字段由设备 TCP 实时推送更新，用于控守通道列表展示 */
    @Column(name = "carrier", length = 32)
    private String carrier;

    @Column(name = "channel_spec", length = 32)
    private String spec;

    @Column(name = "frame_type", length = 16)
    private String frame;

    @Column(name = "snr")
    private Double snr;

    @Column(name = "level")
    private Double level;

    @Column(name = "ddc")
    private Boolean ddc = false;

    @Column(name = "path", length = 255)
    private String path;

    @Column(name = "filename", length = 128)
    private String filename;

    /** size / time */
    @Column(name = "store_mode", length = 16)
    private String storeMode;

    @Column(name = "size_gb")
    private Integer sizeGB;

    @Column(name = "time_min")
    private Integer timeMin;

    public Integer getCh() {
        return ch;
    }

    public void setCh(Integer ch) {
        this.ch = ch;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Long getFreq() {
        return freq;
    }

    public void setFreq(Long freq) {
        this.freq = freq;
    }

    @JsonProperty("sRate")
    public Long getSRate() {
        return sRate;
    }
    public void setSRate(Long sRate) {
        this.sRate = sRate;
    }

    public Long getBitRate() {
        return bitRate;
    }

    public void setBitRate(Long bitRate) {
        this.bitRate = bitRate;
    }

    public String getCodeRate() {
        return codeRate;
    }

    public void setCodeRate(String codeRate) {
        this.codeRate = codeRate;
    }

    public String getBer() {
        return ber;
    }

    public void setBer(String ber) {
        this.ber = ber;
    }

    public String getFer() {
        return fer;
    }

    public void setFer(String fer) {
        this.fer = fer;
    }

    public Integer getGain() {
        return gain;
    }

    public void setGain(Integer gain) {
        this.gain = gain;
    }

    public Long getFrames() {
        return frames;
    }

    public void setFrames(Long frames) {
        this.frames = frames;
    }

    public String getCrc() {
        return crc;
    }

    public void setCrc(String crc) {
        this.crc = crc;
    }

    public String getOffset() {
        return offset;
    }

    public void setOffset(String offset) {
        this.offset = offset;
    }

    public String getRf() {
        return rf;
    }

    public void setRf(String rf) {
        this.rf = rf;
    }

    public String getEmbed() {
        return embed;
    }

    public void setEmbed(String embed) {
        this.embed = embed;
    }

    public String getTransec() {
        return transec;
    }

    public void setTransec(String transec) {
        this.transec = transec;
    }

    public String getSecState() {
        return secState;
    }

    public void setSecState(String secState) {
        this.secState = secState;
    }

    public String getReserved() {
        return reserved;
    }

    public void setReserved(String reserved) {
        this.reserved = reserved;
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

    public Boolean getDdc() {
        return ddc;
    }

    public void setDdc(Boolean ddc) {
        this.ddc = ddc;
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

    public String getStoreMode() {
        return storeMode;
    }

    public void setStoreMode(String storeMode) {
        this.storeMode = storeMode;
    }

    public Integer getSizeGB() {
        return sizeGB;
    }

    public void setSizeGB(Integer sizeGB) {
        this.sizeGB = sizeGB;
    }

    public Integer getTimeMin() {
        return timeMin;
    }

    public void setTimeMin(Integer timeMin) {
        this.timeMin = timeMin;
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

    public Double getLevel() {
        return level;
    }

    public void setLevel(Double level) {
        this.level = level;
    }
}
