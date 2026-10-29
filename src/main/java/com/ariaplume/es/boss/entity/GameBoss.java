package com.ariaplume.es.boss.entity;

import java.time.LocalDateTime;

public class GameBoss {

    private Long id;
    private Long gameId;
    private Long bossId;
    private Long releasedByPlayerId;
    private Long sourceInvestigationCardId;
    private String status;
    private Integer progressCount;
    private Integer requiredProgress;
    private Long convertedPartnerId;
    private LocalDateTime releasedAt;
    private LocalDateTime resolvedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getGameId() {
        return gameId;
    }

    public void setGameId(Long gameId) {
        this.gameId = gameId;
    }

    public Long getBossId() {
        return bossId;
    }

    public void setBossId(Long bossId) {
        this.bossId = bossId;
    }

    public Long getReleasedByPlayerId() {
        return releasedByPlayerId;
    }

    public void setReleasedByPlayerId(Long releasedByPlayerId) {
        this.releasedByPlayerId = releasedByPlayerId;
    }

    public Long getSourceInvestigationCardId() {
        return sourceInvestigationCardId;
    }

    public void setSourceInvestigationCardId(Long sourceInvestigationCardId) {
        this.sourceInvestigationCardId = sourceInvestigationCardId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getProgressCount() {
        return progressCount;
    }

    public void setProgressCount(Integer progressCount) {
        this.progressCount = progressCount;
    }

    public Integer getRequiredProgress() {
        return requiredProgress;
    }

    public void setRequiredProgress(Integer requiredProgress) {
        this.requiredProgress = requiredProgress;
    }

    public Long getConvertedPartnerId() {
        return convertedPartnerId;
    }

    public void setConvertedPartnerId(Long convertedPartnerId) {
        this.convertedPartnerId = convertedPartnerId;
    }

    public LocalDateTime getReleasedAt() {
        return releasedAt;
    }

    public void setReleasedAt(LocalDateTime releasedAt) {
        this.releasedAt = releasedAt;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(LocalDateTime resolvedAt) {
        this.resolvedAt = resolvedAt;
    }
}
