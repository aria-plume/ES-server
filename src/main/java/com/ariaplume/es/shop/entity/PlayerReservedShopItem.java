package com.ariaplume.es.shop.entity;

import java.time.LocalDateTime;

public class PlayerReservedShopItem {

    private Long id;
    private Long gameId;
    private Long playerId;
    private Long itemId;
    private Long itemCardId;
    private Long sourceShelfSlotId;
    private Integer buyPrice;
    private String status;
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

    public Long getPlayerId() {
        return playerId;
    }

    public void setPlayerId(Long playerId) {
        this.playerId = playerId;
    }

    public Long getItemId() {
        return itemId;
    }

    public void setItemId(Long itemId) {
        this.itemId = itemId;
    }

    public Long getItemCardId() {
        return itemCardId;
    }

    public void setItemCardId(Long itemCardId) {
        this.itemCardId = itemCardId;
    }

    public Long getSourceShelfSlotId() {
        return sourceShelfSlotId;
    }

    public void setSourceShelfSlotId(Long sourceShelfSlotId) {
        this.sourceShelfSlotId = sourceShelfSlotId;
    }

    public Integer getBuyPrice() {
        return buyPrice;
    }

    public void setBuyPrice(Integer buyPrice) {
        this.buyPrice = buyPrice;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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
