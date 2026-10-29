package com.ariaplume.es.partner.vo;

import com.ariaplume.es.game.vo.CheckLogVO;

import java.util.List;

public class PartnerOfferResultVO {

    private Long offerId;
    private Integer socialCost;
    private Integer socialAfter;
    private Integer checkResult;
    private Integer offeredCount;
    private CheckLogVO checkLog;
    private List<PartnerOfferCardVO> cards;

    public PartnerOfferResultVO() { }

    public void refreshSocial(Integer social) {
        this.socialAfter = social;
    }

    public PartnerOfferResultVO(Long offerId,
                                Integer socialCost,
                                Integer socialAfter,
                                Integer checkResult,
                                Integer offeredCount,
                                CheckLogVO checkLog,
                                List<PartnerOfferCardVO> cards) {
        this.offerId = offerId;
        this.socialCost = socialCost;
        this.socialAfter = socialAfter;
        this.checkResult = checkResult;
        this.offeredCount = offeredCount;
        this.checkLog = checkLog;
        this.cards = cards;
    }

    public Long getOfferId() {
        return offerId;
    }

    public Integer getSocialCost() {
        return socialCost;
    }

    public Integer getSocialAfter() {
        return socialAfter;
    }

    public Integer getCheckResult() {
        return checkResult;
    }

    public Integer getOfferedCount() {
        return offeredCount;
    }

    public CheckLogVO getCheckLog() {
        return checkLog;
    }

    public List<PartnerOfferCardVO> getCards() {
        return cards;
    }
}
