package com.ariaplume.es.quest.vo;

/** 普通任务的达成快照、提交资格与实际入账，三者不混用。 */
public record QuestSubmissionVO(int protocolVersion, boolean targetsLocked, Long achievedPersonalTurn,
                                Long earliestSubmitPersonalTurn, boolean canSubmit, String unavailableReason,
                                RewardPreview rewardPreview, RewardPaid rewardPaid) {
    public record RewardPreview(int coins, int prestige, int partnerCoins, int itemCount) { }
    public record RewardPaid(int coins, int prestige, int partnerCoins, int pendingItemRewardCount) { }
}
