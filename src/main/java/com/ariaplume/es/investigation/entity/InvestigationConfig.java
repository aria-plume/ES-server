package com.ariaplume.es.investigation.entity;

import java.time.LocalDateTime;

public class InvestigationConfig {

    private Long id;
    private Long cellId;
    private String requiredCellTag;
    private String pointCode;
    private String pointName;
    private Integer difficulty;
    private String socialCostMode;
    private Integer enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCellId() {
        return cellId;
    }

    public void setCellId(Long cellId) {
        this.cellId = cellId;
    }

    public String getRequiredCellTag() {
        return requiredCellTag;
    }

    public void setRequiredCellTag(String requiredCellTag) {
        this.requiredCellTag = requiredCellTag;
    }

    public String getPointCode() {
        return pointCode;
    }

    public void setPointCode(String pointCode) {
        this.pointCode = pointCode;
    }

    public String getPointName() {
        return pointName;
    }

    public void setPointName(String pointName) {
        this.pointName = pointName;
    }

    public Integer getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(Integer difficulty) {
        this.difficulty = difficulty;
    }

    public String getSocialCostMode() {
        return socialCostMode;
    }

    public void setSocialCostMode(String socialCostMode) {
        this.socialCostMode = socialCostMode;
    }

    public Integer getEnabled() {
        return enabled;
    }

    public void setEnabled(Integer enabled) {
        this.enabled = enabled;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
