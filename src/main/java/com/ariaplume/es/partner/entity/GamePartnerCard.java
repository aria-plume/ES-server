package com.ariaplume.es.partner.entity;

public class GamePartnerCard {

    private Long id;
    private Long gameId;
    private Long partnerId;
    private String cardStatus;
    private Long ownerPlayerId;
    private Long playerPartnerId;
    private Long offerId;
    private Integer offerSlotNo;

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

    public Long getPartnerId() {
        return partnerId;
    }

    public void setPartnerId(Long partnerId) {
        this.partnerId = partnerId;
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

    public Long getPlayerPartnerId() {
        return playerPartnerId;
    }

    public void setPlayerPartnerId(Long playerPartnerId) {
        this.playerPartnerId = playerPartnerId;
    }

    public Long getOfferId() {
        return offerId;
    }

    public void setOfferId(Long offerId) {
        this.offerId = offerId;
    }

    public Integer getOfferSlotNo() {
        return offerSlotNo;
    }

    public void setOfferSlotNo(Integer offerSlotNo) {
        this.offerSlotNo = offerSlotNo;
    }
}
