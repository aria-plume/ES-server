package com.ariaplume.es.boss.vo;

import com.ariaplume.es.game.vo.CheckLogVO;

import java.util.List;

public class BossProgressResultVO {

    private final GameBossVO boss;
    private final Integer socialCost;
    private final Integer socialAfter;
    private final Boolean success;
    private final Boolean defeated;
    private final Integer rewardPrestige;
    private final Integer rewardCoins;
    private final Integer prestigeBefore;
    private final Integer prestigeAfter;
    private final Integer coinsBefore;
    private final Integer coinsAfter;
    private final CheckLogVO bossCheckLog;
    private final Integer prestigeTransferAmount;
    private final List<String> effectLogs;
    private final CheckLogVO checkLog;

    public BossProgressResultVO(GameBossVO boss,
                                Integer socialCost,
                                Integer socialAfter,
                                Boolean success,
                                Boolean defeated,
                                Integer rewardPrestige,
                                Integer rewardCoins,
                                Integer prestigeBefore,
                                Integer prestigeAfter,
                                Integer coinsBefore,
                                Integer coinsAfter,
                                CheckLogVO bossCheckLog,
                                Integer prestigeTransferAmount,
                                List<String> effectLogs,
                                CheckLogVO checkLog) {
        this.boss = boss;
        this.socialCost = socialCost;
        this.socialAfter = socialAfter;
        this.success = success;
        this.defeated = defeated;
        this.rewardPrestige = rewardPrestige;
        this.rewardCoins = rewardCoins;
        this.prestigeBefore = prestigeBefore;
        this.prestigeAfter = prestigeAfter;
        this.coinsBefore = coinsBefore;
        this.coinsAfter = coinsAfter;
        this.bossCheckLog = bossCheckLog;
        this.prestigeTransferAmount = prestigeTransferAmount;
        this.effectLogs = effectLogs;
        this.checkLog = checkLog;
    }

    public GameBossVO getBoss() {
        return boss;
    }

    public Integer getSocialCost() {
        return socialCost;
    }

    public Integer getSocialAfter() {
        return socialAfter;
    }

    public Boolean getSuccess() {
        return success;
    }

    public Boolean getDefeated() {
        return defeated;
    }

    public Integer getRewardPrestige() {
        return rewardPrestige;
    }

    public Integer getRewardCoins() {
        return rewardCoins;
    }

    public Integer getPrestigeBefore() {
        return prestigeBefore;
    }

    public Integer getPrestigeAfter() {
        return prestigeAfter;
    }

    public Integer getCoinsBefore() {
        return coinsBefore;
    }

    public Integer getCoinsAfter() {
        return coinsAfter;
    }

    public CheckLogVO getBossCheckLog() {
        return bossCheckLog;
    }

    public Integer getPrestigeTransferAmount() {
        return prestigeTransferAmount;
    }

    public List<String> getEffectLogs() {
        return effectLogs;
    }

    public CheckLogVO getCheckLog() {
        return checkLog;
    }
}
