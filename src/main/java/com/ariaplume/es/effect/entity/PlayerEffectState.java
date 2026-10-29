package com.ariaplume.es.effect.entity;

import java.time.LocalDateTime;

public class PlayerEffectState {

    private Long id;
    private Long gameId;
    private Long sourcePlayerId;
    private Long targetPlayerId;
    private Long sourceItemId;
    private String specialEffectId;
    private String status;
    private Integer startRound;
    private Long startTurnSeq;
    private Integer expireRound;
    private Long expireTurnSeq;
    private Integer remainingTriggerCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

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

    public Long getSourcePlayerId() {
        return sourcePlayerId;
    }

    public void setSourcePlayerId(Long sourcePlayerId) {
        this.sourcePlayerId = sourcePlayerId;
    }

    public Long getTargetPlayerId() {
        return targetPlayerId;
    }

    public void setTargetPlayerId(Long targetPlayerId) {
        this.targetPlayerId = targetPlayerId;
    }

    public Long getSourceItemId() {
        return sourceItemId;
    }

    public void setSourceItemId(Long sourceItemId) {
        this.sourceItemId = sourceItemId;
    }

    public String getSpecialEffectId() {
        return specialEffectId;
    }

    public void setSpecialEffectId(String specialEffectId) {
        this.specialEffectId = specialEffectId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getStartRound() {
        return startRound;
    }

    public void setStartRound(Integer startRound) {
        this.startRound = startRound;
    }

    public Long getStartTurnSeq() {
        return startTurnSeq;
    }

    public void setStartTurnSeq(Long startTurnSeq) {
        this.startTurnSeq = startTurnSeq;
    }

    public Integer getExpireRound() {
        return expireRound;
    }

    public void setExpireRound(Integer expireRound) {
        this.expireRound = expireRound;
    }

    public Long getExpireTurnSeq() {
        return expireTurnSeq;
    }

    public void setExpireTurnSeq(Long expireTurnSeq) {
        this.expireTurnSeq = expireTurnSeq;
    }

    public Integer getRemainingTriggerCount() {
        return remainingTriggerCount;
    }

    public void setRemainingTriggerCount(Integer remainingTriggerCount) {
        this.remainingTriggerCount = remainingTriggerCount;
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
