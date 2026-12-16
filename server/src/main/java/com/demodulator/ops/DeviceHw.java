package com.demodulator.ops;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * 硬件状态卡片（服务器硬件 / 信号处理设备两组）
 */
@Entity
@Table(name = "device_hw")
public class DeviceHw {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** server / board */
    @Column(name = "group_key", nullable = false, length = 32)
    private String groupKey;

    @Column(name = "group_title", nullable = false, length = 64)
    private String groupTitle;

    @Column(name = "group_note", nullable = false, length = 255)
    private String groupNote;

    @Column(name = "name", nullable = false, length = 64)
    private String name;

    @Column(name = "icon", nullable = false, length = 16)
    private String icon;

    /** 正常 / 告警 / 故障 / 已断电 / 重启中 */
    @Column(name = "status", nullable = false, length = 16)
    private String status;

    @Column(name = "sub_text", nullable = false, length = 128)
    private String sub;

    @Column(name = "metric_label", nullable = false, length = 32)
    private String metricLabel;

    @Column(name = "metric_value", nullable = false, length = 48)
    private String metricValue;

    @Column(name = "bar")
    private Integer bar;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getGroupKey() {
        return groupKey;
    }

    public void setGroupKey(String groupKey) {
        this.groupKey = groupKey;
    }

    public String getGroupTitle() {
        return groupTitle;
    }

    public void setGroupTitle(String groupTitle) {
        this.groupTitle = groupTitle;
    }

    public String getGroupNote() {
        return groupNote;
    }

    public void setGroupNote(String groupNote) {
        this.groupNote = groupNote;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getIcon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getSub() {
        return sub;
    }

    public void setSub(String sub) {
        this.sub = sub;
    }

    public String getMetricLabel() {
        return metricLabel;
    }

    public void setMetricLabel(String metricLabel) {
        this.metricLabel = metricLabel;
    }

    public String getMetricValue() {
        return metricValue;
    }

    public void setMetricValue(String metricValue) {
        this.metricValue = metricValue;
    }

    public Integer getBar() {
        return bar;
    }

    public void setBar(Integer bar) {
        this.bar = bar;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }
}
