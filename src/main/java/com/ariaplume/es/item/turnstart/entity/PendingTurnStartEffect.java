package com.ariaplume.es.item.turnstart.entity;

public class PendingTurnStartEffect {

    private Long id;
    private Long gameId;
    private Long playerId;
    private Long turnSeq;
    private Long sourcePlayerItemId;
    private Long itemId;
    private String itemName;
    private String effectId;
    private String status;
    private String resultMessage;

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

    public Long getTurnSeq() {
        return turnSeq;
    }

    public void setTurnSeq(Long turnSeq) {
        this.turnSeq = turnSeq;
    }

    public Long getSourcePlayerItemId() {
        return sourcePlayerItemId;
    }

    public void setSourcePlayerItemId(Long sourcePlayerItemId) {
        this.sourcePlayerItemId = sourcePlayerItemId;
    }

    public Long getItemId() {
        return itemId;
    }

    public void setItemId(Long itemId) {
        this.itemId = itemId;
    }

    public String getItemName() {
        return itemName;
    }

    public void setItemName(String itemName) {
        this.itemName = itemName;
    }

    public String getEffectId() {
        return effectId;
    }

    public void setEffectId(String effectId) {
        this.effectId = effectId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getResultMessage() {
        return resultMessage;
    }

    public void setResultMessage(String resultMessage) {
        this.resultMessage = resultMessage;
    }
}
