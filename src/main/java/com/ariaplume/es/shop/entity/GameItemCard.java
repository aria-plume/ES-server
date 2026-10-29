package com.ariaplume.es.shop.entity;

import java.time.LocalDateTime;

public class GameItemCard {

    private Long id;
    private Long gameId;
    private Long itemId;
    private String cardStatus;
    private Long ownerPlayerId;
    private Long shopShelfId;
    private Long playerItemId;
    private String discardReason;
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

    public Long getItemId() {
        return itemId;
    }

    public void setItemId(Long itemId) {
        this.itemId = itemId;
    }

    public String getCardStatus() {
        return cardStatus;
    }

    public void setCardStatus(String cardStatus) {
        this.cardStatus = cardStatus;
    }

    public Long getOwnerPlayerId() {
        return ownerPlayerId;
    }

    public void setOwnerPlayerId(Long ownerPlayerId) {
        this.ownerPlayerId = ownerPlayerId;
    }

    public Long getShopShelfId() {
        return shopShelfId;
    }

    public void setShopShelfId(Long shopShelfId) {
        this.shopShelfId = shopShelfId;
    }

    public Long getPlayerItemId() {
        return playerItemId;
    }

    public void setPlayerItemId(Long playerItemId) {
        this.playerItemId = playerItemId;
    }

    public String getDiscardReason() {
        return discardReason;
    }

    public void setDiscardReason(String discardReason) {
        this.discardReason = discardReason;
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
