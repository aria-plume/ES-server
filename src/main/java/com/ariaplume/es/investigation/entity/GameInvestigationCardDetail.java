package com.ariaplume.es.investigation.entity;

public class GameInvestigationCardDetail {

    private Long gameCardId;
    private Long investigationCardId;
    private String cardCode;
    private String cardName;
    private String cardType;
    private String targetType;
    private Long targetId;
    private String cardText;

    public Long getGameCardId() {
        return gameCardId;
    }

    public void setGameCardId(Long gameCardId) {
        this.gameCardId = gameCardId;
    }

    public Long getInvestigationCardId() {
        return investigationCardId;
    }

    public void setInvestigationCardId(Long investigationCardId) {
        this.investigationCardId = investigationCardId;
    }

    public String getCardCode() {
        return cardCode;
    }

    public void setCardCode(String cardCode) {
        this.cardCode = cardCode;
    }

    public String getCardName() {
        return cardName;
    }

    public void setCardName(String cardName) {
        this.cardName = cardName;
    }

    public String getCardType() {
        return cardType;
    }

    public void setCardType(String cardType) {
        this.cardType = cardType;
    }

    public String getTargetType() {
        return targetType;
    }

    public void setTargetType(String targetType) {
        this.targetType = targetType;
    }

    public Long getTargetId() {
        return targetId;
    }

    public void setTargetId(Long targetId) {
        this.targetId = targetId;
    }

    public String getCardText() {
        return cardText;
    }

    public void setCardText(String cardText) {
        this.cardText = cardText;
    }
}
