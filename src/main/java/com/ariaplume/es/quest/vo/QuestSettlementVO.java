package com.ariaplume.es.quest.vo;

/** 金币为本次实际入账总额，伙伴加成是其组成部分；余额独立返回。 */
public record QuestSettlementVO(long playerQuestId, long questId, int coinsGranted,
                                int prestigeGranted, int partnerBonusCoins, int coinsAfter,
                                int prestigeAfter, int pendingItemRewardCount) { }
