package com.ariaplume.es.partner.entity;

public class PlayerPartner {

    private Long id;
    private Long gameId;
    private Long playerId;
    private Long partnerId;
    private Long partnerCardId;
    private String status;
    private Long effectiveTurnSeq;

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

    public Long getPartnerId() {
        return partnerId;
    }

    public void setPartnerId(Long partnerId) {
        this.partnerId = partnerId;
    }

    public Long getPartnerCardId() {
        return partnerCardId;
    }

    public void setPartnerCardId(Long partnerCardId) {
        this.partnerCardId = partnerCardId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getEffectiveTurnSeq() {
        return effectiveTurnSeq;
    }

    public void setEffectiveTurnSeq(Long effectiveTurnSeq) {
        this.effectiveTurnSeq = effectiveTurnSeq;
    }
}
