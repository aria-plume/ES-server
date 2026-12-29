package com.ariaplume.es.quest.vo;

import com.ariaplume.es.quest.entity.PlayerQuestDetail;

// 纯展示转换，不依赖旧任务查询或结算服务。
public final class PlayerQuestViews {
    private PlayerQuestViews() {}
    public static PlayerQuestVO toPlayerQuestVO(PlayerQuestDetail questDetail) {
        return new PlayerQuestVO(
                questDetail.getPlayerQuestId(),
                questDetail.getQuestId(),
                questDetail.getQuestCode(),
                questDetail.getQuestName(),
                questDetail.getBackground(),
                questDetail.getDescription(),
                questDetail.getRewardText(),
                questDetail.getLocationText(),
                questDetail.getDifficultyLevel(),
                questDetail.getCheckAttributeTypes(),
                questDetail.getTriggerType(),
                questDetail.getProgress(),
                questDetail.getTargetCount(),
                questDetail.getProgressMode(),
                questDetail.getStatus(),
                questDetail.getRewardCoins(),
                questDetail.getRewardPrestige(),
                questDetail.getRewardItemCount(),
                questDetail.getRequiredCellId(),
                questDetail.getRequiredCellTag(),
                questDetail.getRequiredQuestPointCode(),
                questDetail.getRequiredItemId(),
                questDetail.getRequiredItemCategory(),
                questDetail.getRequiredCoinCost(),
                questDetail.getRequiredSocialCost(),
                questDetail.getRequiredPrestigeCost(),
                questDetail.getRequiredSuccessAttributes(),
                questDetail.getRequiredAttributeType(),
                questDetail.getRequiredAttributeValue(),
                questDetail.getCompletedSuccessAttributes(),
                questDetail.getImplementationStatus(),
                questDetail.getImplementationNote(),
                questDetail.getCompletedAt()
        );
    }
}
