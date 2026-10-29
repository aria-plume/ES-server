package com.ariaplume.es.investigation.vo;

import com.ariaplume.es.game.vo.CheckLogVO;

public class InvestigationResultVO {

    private Long investigationPointId;
    private Long cellId;
    private String pointName;
    private Integer socialCost;
    private Integer remainingSocial;
    private Boolean success;
    private Integer equivalentPrestigeGain;
    private InvestigationCardVO drawnCard;
    private Boolean rewardResolved;
    private String rewardMessage;
    private CheckLogVO checkLog;

    public InvestigationResultVO(Long investigationPointId,
                                 Long cellId,
                                 String pointName,
                                 Integer socialCost,
                                 Integer remainingSocial,
                                 Boolean success,
                                 Integer equivalentPrestigeGain,
                                 InvestigationCardVO drawnCard,
                                 Boolean rewardResolved,
                                 String rewardMessage,
                                 CheckLogVO checkLog) {
        this.investigationPointId = investigationPointId;
        this.cellId = cellId;
        this.pointName = pointName;
        this.socialCost = socialCost;
        this.remainingSocial = remainingSocial;
        this.success = success;
        this.equivalentPrestigeGain = equivalentPrestigeGain;
        this.drawnCard = drawnCard;
        this.rewardResolved = rewardResolved;
        this.rewardMessage = rewardMessage;
        this.checkLog = checkLog;
    }

    public Long getInvestigationPointId() {
        return investigationPointId;
    }

    public Long getCellId() {
        return cellId;
    }

    public String getPointName() {
        return pointName;
    }

    public Integer getSocialCost() {
        return socialCost;
    }

    public Integer getRemainingSocial() {
        return remainingSocial;
    }

    public void refreshSocial(Integer social) {
        this.remainingSocial = social;
    }

    public Boolean getSuccess() {
        return success;
    }

    public Integer getEquivalentPrestigeGain() {
        return equivalentPrestigeGain;
    }

    public InvestigationCardVO getDrawnCard() {
        return drawnCard;
    }

    public Boolean getRewardResolved() {
        return rewardResolved;
    }

    public String getRewardMessage() {
        return rewardMessage;
    }

    public CheckLogVO getCheckLog() {
        return checkLog;
    }
}
