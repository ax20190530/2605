package com.demodulator.ops;

import com.fasterxml.jackson.annotation.JsonFormat;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.LocalDateTime;

/**
 * 数据存储配置（日志数据 / 系统数据的保留策略）
 */
@Entity
@Table(name = "storage_config")
public class StorageConfig {

    @Id
    private Integer id;

    @Column(name = "store_on", nullable = false)
    private Boolean storeOn = true;

    @Column(name = "log_keep", nullable = false)
    private Integer logKeep = 30;

    @Column(name = "log_check", nullable = false)
    private Integer logCheck = 1440;

    @Column(name = "data_keep", nullable = false)
    private Integer dataKeep = 3;

    @Column(name = "data_check", nullable = false)
    private Integer dataCheck = 1440;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Boolean getStoreOn() {
        return storeOn;
    }

    public void setStoreOn(Boolean storeOn) {
        this.storeOn = storeOn;
    }

    public Integer getLogKeep() {
        return logKeep;
    }

    public void setLogKeep(Integer logKeep) {
        this.logKeep = logKeep;
    }

    public Integer getLogCheck() {
        return logCheck;
    }

    public void setLogCheck(Integer logCheck) {
        this.logCheck = logCheck;
    }

    public Integer getDataKeep() {
        return dataKeep;
    }

    public void setDataKeep(Integer dataKeep) {
        this.dataKeep = dataKeep;
    }

    public Integer getDataCheck() {
        return dataCheck;
    }

    public void setDataCheck(Integer dataCheck) {
        this.dataCheck = dataCheck;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
