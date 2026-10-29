package com.ariaplume.es.partner.entity;

public class PartnerBondTriggerRecord {

    private Long id;
    private Long gameId;
    private Long playerId;
    private String effectId;
    private Long triggeredTurnSeq;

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

    public String getEffectId() {
        return effectId;
    }

    public void setEffectId(String effectId) {
        this.effectId = effectId;
    }

    public Long getTriggeredTurnSeq() {
        return triggeredTurnSeq;
    }

    public void setTriggeredTurnSeq(Long triggeredTurnSeq) {
        this.triggeredTurnSeq = triggeredTurnSeq;
    }
}
