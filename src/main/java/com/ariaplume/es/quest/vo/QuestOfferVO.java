package com.ariaplume.es.quest.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

public class QuestOfferVO {

    private Long offerId;
    private Long questId;
    private Integer slotNo;
    private String questCode;
    private String questName;
    private String background;
    private String description;
    private String rewardText;
    private String locationText;
    private Integer difficultyLevel;
    private String checkAttributeTypes;
    private String checkAttributeTypesText;
    private String triggerType;
    private String triggerTypeText;
    private Integer targetCount;
    private Integer rewardCoins;
    private Integer rewardPrestige;
    private Integer rewardItemCount;
    private Long requiredCellId;
    private String requiredCellTag;
    private String requiredQuestPointCode;
    private Long requiredItemId;
    private String requiredItemCategory;
    private Integer requiredCoinCost;
    private Integer requiredSocialCost;
    private Integer requiredPrestigeCost;
    private String requiredAttributeType;
    private String requiredAttributeTypeText;
    private Integer requiredAttributeValue;
    private String implementationStatus;
    private String implementationStatusText;
    private String implementationNote;

    public QuestOfferVO(Long offerId,
                        Long questId,
                        Integer slotNo,
                        String questCode,
                        String questName,
                        String background,
                        String description,
                        String rewardText,
                        String locationText,
                        Integer difficultyLevel,
                        String checkAttributeTypes,
                        String triggerType,
                        Integer targetCount,
                        Integer rewardCoins,
                        Integer rewardPrestige,
                        Integer rewardItemCount,
                        Long requiredCellId,
                        String requiredCellTag,
                        String requiredQuestPointCode,
                        Long requiredItemId,
                        String requiredItemCategory,
                        Integer requiredCoinCost,
                        Integer requiredSocialCost,
                        Integer requiredPrestigeCost,
                        String requiredAttributeType,
                        Integer requiredAttributeValue,
                        String implementationStatus,
                        String implementationNote) {
        this.offerId = offerId;
        this.questId = questId;
        this.slotNo = slotNo;
        this.questCode = questCode;
        this.questName = questName;
        this.background = background;
        this.description = description;
        this.rewardText = rewardText;
        this.locationText = locationText;
        this.difficultyLevel = difficultyLevel;
        this.checkAttributeTypes = checkAttributeTypes;
        this.checkAttributeTypesText = ChineseTextMapper.attributeListText(checkAttributeTypes);
        this.triggerType = triggerType;
        this.triggerTypeText = ChineseTextMapper.triggerTypeText(triggerType);
        this.targetCount = targetCount;
        this.rewardCoins = rewardCoins;
        this.rewardPrestige = rewardPrestige;
        this.rewardItemCount = rewardItemCount;
        this.requiredCellId = requiredCellId;
        this.requiredCellTag = requiredCellTag;
        this.requiredQuestPointCode = requiredQuestPointCode;
        this.requiredItemId = requiredItemId;
        this.requiredItemCategory = requiredItemCategory;
        this.requiredCoinCost = requiredCoinCost;
        this.requiredSocialCost = requiredSocialCost;
        this.requiredPrestigeCost = requiredPrestigeCost;
        this.requiredAttributeType = requiredAttributeType;
        this.requiredAttributeTypeText = ChineseTextMapper.attributeText(requiredAttributeType);
        this.requiredAttributeValue = requiredAttributeValue;
        this.implementationStatus = implementationStatus;
        this.implementationStatusText = ChineseTextMapper.statusText(implementationStatus);
        this.implementationNote = implementationNote;
    }

    public Long getOfferId() {
        return offerId;
    }

    public Long getQuestId() {
        return questId;
    }

    public Integer getSlotNo() {
        return slotNo;
    }

    public String getQuestCode() {
        return questCode;
    }

    public String getQuestName() {
        return questName;
    }

    public String getBackground() {
        return background;
    }

    public String getDescription() {
        return description;
    }

    public String getRewardText() {
        return rewardText;
    }

    public String getLocationText() {
        return locationText;
    }

    public Integer getDifficultyLevel() {
        return difficultyLevel;
    }

    public String getCheckAttributeTypes() {
        return checkAttributeTypes;
    }

    public String getCheckAttributeTypesText() {
        return checkAttributeTypesText;
    }

    public String getTriggerType() {
        return triggerType;
    }

    public String getTriggerTypeText() {
        return triggerTypeText;
    }

    public Integer getTargetCount() {
        return targetCount;
    }

    public Integer getRewardCoins() {
        return rewardCoins;
    }

    public Integer getRewardPrestige() {
        return rewardPrestige;
    }

    public Integer getRewardItemCount() {
        return rewardItemCount;
    }

    public Long getRequiredCellId() {
        return requiredCellId;
    }

    public String getRequiredCellTag() {
        return requiredCellTag;
    }

    public String getRequiredQuestPointCode() {
        return requiredQuestPointCode;
    }

    public Long getRequiredItemId() {
        return requiredItemId;
    }

    public String getRequiredItemCategory() {
        return requiredItemCategory;
    }

    public Integer getRequiredCoinCost() {
        return requiredCoinCost;
    }

    public Integer getRequiredSocialCost() {
        return requiredSocialCost;
    }

    public Integer getRequiredPrestigeCost() {
        return requiredPrestigeCost;
    }

    public String getRequiredAttributeType() {
        return requiredAttributeType;
    }

    public String getRequiredAttributeTypeText() {
        return requiredAttributeTypeText;
    }

    public Integer getRequiredAttributeValue() {
        return requiredAttributeValue;
    }

    public String getImplementationStatus() {
        return implementationStatus;
    }

    public String getImplementationStatusText() {
        return implementationStatusText;
    }

    public String getImplementationNote() {
        return implementationNote;
    }
}
