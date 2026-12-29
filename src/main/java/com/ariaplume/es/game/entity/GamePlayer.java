package com.ariaplume.es.game.entity;

import java.time.LocalDateTime;

public class GamePlayer {

    private Long id;
    private Long gameId;
    private Long userId;
    private Long initialCharacterId;
    private Integer turnOrder;
    private Long currentCellId;
    private Integer coins;
    private Integer prestige;
    private Integer currentSpeedPoints;
    private Integer currentSocialPoints;
    private Integer isConnected;
    private LocalDateTime disconnectedAt;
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

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getInitialCharacterId() {
        return initialCharacterId;
    }

    public void setInitialCharacterId(Long initialCharacterId) {
        this.initialCharacterId = initialCharacterId;
    }

    public Integer getTurnOrder() {
        return turnOrder;
    }

    public void setTurnOrder(Integer turnOrder) {
        this.turnOrder = turnOrder;
    }

    public Long getCurrentCellId() {
        return currentCellId;
    }

    public void setCurrentCellId(Long currentCellId) {
        this.currentCellId = currentCellId;
    }

    public Integer getCoins() {
        return coins;
    }

    public void setCoins(Integer coins) {
        this.coins = coins;
    }

    public Integer getPrestige() {
        return prestige;
    }

    public void setPrestige(Integer prestige) {
        this.prestige = prestige;
    }

    public Integer getCurrentSpeedPoints() {
        return currentSpeedPoints;
    }

    public void setCurrentSpeedPoints(Integer currentSpeedPoints) {
        this.currentSpeedPoints = currentSpeedPoints;
    }

    public Integer getCurrentSocialPoints() {
        return currentSocialPoints;
    }

    public void setCurrentSocialPoints(Integer currentSocialPoints) {
        this.currentSocialPoints = currentSocialPoints;
    }

    public Integer getIsConnected() {
        return isConnected;
    }

    public void setIsConnected(Integer isConnected) {
        this.isConnected = isConnected;
    }

    public LocalDateTime getDisconnectedAt() {
        return disconnectedAt;
    }

    public void setDisconnectedAt(LocalDateTime disconnectedAt) {
        this.disconnectedAt = disconnectedAt;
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
