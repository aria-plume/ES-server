package com.ariaplume.es.work.vo;

import com.ariaplume.es.game.vo.CheckLogVO;

public class WorkResultVO {

    private Integer socialCost;
    private Integer remainingSocial;
    private Integer rewardCoins;
    private Integer coinsAfter;
    private CheckLogVO checkLog;
    private Boolean forceEndTurn;

    public WorkResultVO(Integer socialCost,
                        Integer remainingSocial,
                        Integer rewardCoins,
                        Integer coinsAfter,
                        CheckLogVO checkLog,
                        Boolean forceEndTurn) {
        this.socialCost = socialCost;
        this.remainingSocial = remainingSocial;
        this.rewardCoins = rewardCoins;
        this.coinsAfter = coinsAfter;
        this.checkLog = checkLog;
        this.forceEndTurn = forceEndTurn;
    }

    public Integer getSocialCost() {
        return socialCost;
    }

    public Integer getRemainingSocial() {
        return remainingSocial;
    }

    public Integer getRewardCoins() {
        return rewardCoins;
    }

    public Integer getCoinsAfter() {
        return coinsAfter;
    }

    public CheckLogVO getCheckLog() {
        return checkLog;
    }

    public Boolean getForceEndTurn() {
        return forceEndTurn;
    }
}
