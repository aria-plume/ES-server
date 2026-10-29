package com.ariaplume.es.effect.entity;

import java.time.LocalDateTime;

public class GameMapEffectState {

    private Long id;
    private Long gameId;
    private Long mapId;
    private Long sourcePlayerId;
    private Long sourceItemId;
    private Long targetCellId;
    private String specialEffectId;
    private Integer rangeDistance;
    private Integer difficultyModifier;
    private String status;
    private Integer startRound;
    private Long startTurnSeq;
    private Integer expireRound;
    private Long expireTurnSeq;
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

    public Long getMapId() {
        return mapId;
    }

    public void setMapId(Long mapId) {
        this.mapId = mapId;
    }

    public Long getSourcePlayerId() {
        return sourcePlayerId;
    }

    public void setSourcePlayerId(Long sourcePlayerId) {
        this.sourcePlayerId = sourcePlayerId;
    }

    public Long getSourceItemId() {
        return sourceItemId;
    }

    public void setSourceItemId(Long sourceItemId) {
        this.sourceItemId = sourceItemId;
    }

    public Long getTargetCellId() {
        return targetCellId;
    }

    public void setTargetCellId(Long targetCellId) {
        this.targetCellId = targetCellId;
    }

    public String getSpecialEffectId() {
        return specialEffectId;
    }

    public void setSpecialEffectId(String specialEffectId) {
        this.specialEffectId = specialEffectId;
    }

    public Integer getRangeDistance() {
        return rangeDistance;
    }

    public void setRangeDistance(Integer rangeDistance) {
        this.rangeDistance = rangeDistance;
    }

    public Integer getDifficultyModifier() {
        return difficultyModifier;
    }

    public void setDifficultyModifier(Integer difficultyModifier) {
        this.difficultyModifier = difficultyModifier;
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
