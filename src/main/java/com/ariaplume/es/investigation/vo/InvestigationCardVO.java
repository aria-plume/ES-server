package com.ariaplume.es.investigation.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

public class InvestigationCardVO {

    private Long gameCardId;
    private Long investigationCardId;
    private String cardCode;
    private String cardName;
    private String cardType;
    private String cardTypeText;
    private String targetType;
    private String targetTypeText;
    private Long targetId;
    private String cardText;

    public InvestigationCardVO(Long gameCardId,
                               Long investigationCardId,
                               String cardCode,
                               String cardName,
                               String cardType,
                               String targetType,
                               Long targetId,
                               String cardText) {
        this.gameCardId = gameCardId;
        this.investigationCardId = investigationCardId;
        this.cardCode = cardCode;
        this.cardName = cardName;
        this.cardType = cardType;
        this.cardTypeText = ChineseTextMapper.investigationCardTypeText(cardType);
        this.targetType = targetType;
        this.targetTypeText = ChineseTextMapper.targetTypeText(targetType);
        this.targetId = targetId;
        this.cardText = cardText;
    }

    public Long getGameCardId() {
        return gameCardId;
    }

    public Long getInvestigationCardId() {
        return investigationCardId;
    }

    public String getCardCode() {
        return cardCode;
    }

    public String getCardName() {
        return cardName;
    }

    public String getCardType() {
        return cardType;
    }

    public String getCardTypeText() {
        return cardTypeText;
    }

    public String getTargetType() {
        return targetType;
    }

    public String getTargetTypeText() {
        return targetTypeText;
    }

    public Long getTargetId() {
        return targetId;
    }

    public String getCardText() {
        return cardText;
    }
}
