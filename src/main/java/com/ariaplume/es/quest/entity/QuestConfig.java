package com.ariaplume.es.quest.entity;

public class QuestConfig {

    private Long id;
    private String questCode;
    private String questName;
    private String background;
    private String description;
    private String rewardText;
    private String locationText;
    private Integer difficultyLevel;
    private String checkAttributeTypes;
    private String triggerType;
    private String questPoolType;
    private Integer targetCount;
    private String progressMode;
    private Integer rewardCoins;
    private Integer rewardPrestige;
    private Integer rewardItemCount;
    private String rewardSpecialEffectId;
    private Integer rewardMarginBase;
    private Integer rewardCoinPerMargin;
    private Integer rewardPrestigePerMargin;
    private Integer rewardMarginCap;
    private Integer rewardCoinPerSuccessfulCheck;
    private Integer rewardPrestigePerSuccessfulCheck;
    private Integer rewardFailureCoins;
    private Integer rewardFailurePrestige;
    private Integer rewardFailureItemCount;
    private String requiredSuccessAttributes;
    private Integer requiredCheckFinalValue;
    private String requiredAttributeType;
    private Integer requiredAttributeValue;
    private Long requiredCellId;
    private String requiredCellTag;
    private String requiredHistoryCellTag;
    private String requiredQuestPointCode;
    private Long requiredItemId;
    private String requiredItemCategory;
    private Integer requiredCoinCost;
    private Integer requiredSocialCost;
    private Integer requiredPrestigeCost;
    private String requiredPartnerMode;
    private String requiredPlayerRelation;
    private Integer requireFullSocial;
    private Integer requiredMinTurnsAfterAccept;
    private Integer requiredMaxTurnsAfterAccept;
    private Integer failureSkipTurns;
    private String targetCountDiscountAttributeType;
    private Integer targetCountDiscountBelowValue;
    private Integer targetCountDiscountValue;
    private String onAcceptSpecialEffectId;
    private String implementationStatus;
    private String implementationNote;
    private Integer sourceRow;
    private Integer enabled;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getQuestCode() {
        return questCode;
    }

    public void setQuestCode(String questCode) {
        this.questCode = questCode;
    }

    public String getQuestName() {
        return questName;
    }

    public void setQuestName(String questName) {
        this.questName = questName;
    }

    public String getBackground() {
        return background;
    }

    public void setBackground(String background) {
        this.background = background;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getRewardText() {
        return rewardText;
    }

    public void setRewardText(String rewardText) {
        this.rewardText = rewardText;
    }

    public String getLocationText() {
        return locationText;
    }

    public void setLocationText(String locationText) {
        this.locationText = locationText;
    }

    public Integer getDifficultyLevel() {
        return difficultyLevel;
    }

    public void setDifficultyLevel(Integer difficultyLevel) {
        this.difficultyLevel = difficultyLevel;
    }

    public String getCheckAttributeTypes() {
        return checkAttributeTypes;
    }

    public void setCheckAttributeTypes(String checkAttributeTypes) {
        this.checkAttributeTypes = checkAttributeTypes;
    }

    public String getTriggerType() {
        return triggerType;
    }

    public void setTriggerType(String triggerType) {
        this.triggerType = triggerType;
    }

    public String getQuestPoolType() {
        return questPoolType;
    }

    public void setQuestPoolType(String questPoolType) {
        this.questPoolType = questPoolType;
    }

    public Integer getTargetCount() {
        return targetCount;
    }

    public void setTargetCount(Integer targetCount) {
        this.targetCount = targetCount;
    }

    public String getProgressMode() {
        return progressMode;
    }

    public void setProgressMode(String progressMode) {
        this.progressMode = progressMode;
    }

    public Integer getRewardCoins() {
        return rewardCoins;
    }

    public void setRewardCoins(Integer rewardCoins) {
        this.rewardCoins = rewardCoins;
    }

    public Integer getRewardPrestige() {
        return rewardPrestige;
    }

    public void setRewardPrestige(Integer rewardPrestige) {
        this.rewardPrestige = rewardPrestige;
    }

    public Integer getRewardItemCount() {
        return rewardItemCount;
    }

    public void setRewardItemCount(Integer rewardItemCount) {
        this.rewardItemCount = rewardItemCount;
    }

    public String getRewardSpecialEffectId() {
        return rewardSpecialEffectId;
    }

    public void setRewardSpecialEffectId(String rewardSpecialEffectId) {
        this.rewardSpecialEffectId = rewardSpecialEffectId;
    }

    public Integer getRewardMarginBase() {
        return rewardMarginBase;
    }

    public void setRewardMarginBase(Integer rewardMarginBase) {
        this.rewardMarginBase = rewardMarginBase;
    }

    public Integer getRewardCoinPerMargin() {
        return rewardCoinPerMargin;
    }

    public void setRewardCoinPerMargin(Integer rewardCoinPerMargin) {
        this.rewardCoinPerMargin = rewardCoinPerMargin;
    }

    public Integer getRewardPrestigePerMargin() {
        return rewardPrestigePerMargin;
    }

    public void setRewardPrestigePerMargin(Integer rewardPrestigePerMargin) {
        this.rewardPrestigePerMargin = rewardPrestigePerMargin;
    }

    public Integer getRewardMarginCap() {
        return rewardMarginCap;
    }

    public void setRewardMarginCap(Integer rewardMarginCap) {
        this.rewardMarginCap = rewardMarginCap;
    }

    public Integer getRewardCoinPerSuccessfulCheck() {
        return rewardCoinPerSuccessfulCheck;
    }

    public void setRewardCoinPerSuccessfulCheck(Integer rewardCoinPerSuccessfulCheck) {
        this.rewardCoinPerSuccessfulCheck = rewardCoinPerSuccessfulCheck;
    }

    public Integer getRewardPrestigePerSuccessfulCheck() {
        return rewardPrestigePerSuccessfulCheck;
    }

    public void setRewardPrestigePerSuccessfulCheck(Integer rewardPrestigePerSuccessfulCheck) {
        this.rewardPrestigePerSuccessfulCheck = rewardPrestigePerSuccessfulCheck;
    }

    public Integer getRewardFailureCoins() {
        return rewardFailureCoins;
    }

    public void setRewardFailureCoins(Integer rewardFailureCoins) {
        this.rewardFailureCoins = rewardFailureCoins;
    }

    public Integer getRewardFailurePrestige() {
        return rewardFailurePrestige;
    }

    public void setRewardFailurePrestige(Integer rewardFailurePrestige) {
        this.rewardFailurePrestige = rewardFailurePrestige;
    }

    public Integer getRewardFailureItemCount() {
        return rewardFailureItemCount;
    }

    public void setRewardFailureItemCount(Integer rewardFailureItemCount) {
        this.rewardFailureItemCount = rewardFailureItemCount;
    }

    public String getRequiredSuccessAttributes() {
        return requiredSuccessAttributes;
    }

    public void setRequiredSuccessAttributes(String requiredSuccessAttributes) {
        this.requiredSuccessAttributes = requiredSuccessAttributes;
    }

    public Integer getRequiredCheckFinalValue() {
        return requiredCheckFinalValue;
    }

    public void setRequiredCheckFinalValue(Integer requiredCheckFinalValue) {
        this.requiredCheckFinalValue = requiredCheckFinalValue;
    }

    public String getRequiredAttributeType() {
        return requiredAttributeType;
    }

    public void setRequiredAttributeType(String requiredAttributeType) {
        this.requiredAttributeType = requiredAttributeType;
    }

    public Integer getRequiredAttributeValue() {
        return requiredAttributeValue;
    }

    public void setRequiredAttributeValue(Integer requiredAttributeValue) {
        this.requiredAttributeValue = requiredAttributeValue;
    }

    public Long getRequiredCellId() {
        return requiredCellId;
    }

    public void setRequiredCellId(Long requiredCellId) {
        this.requiredCellId = requiredCellId;
    }

    public String getRequiredCellTag() {
        return requiredCellTag;
    }

    public void setRequiredCellTag(String requiredCellTag) {
        this.requiredCellTag = requiredCellTag;
    }

    public String getRequiredHistoryCellTag() {
        return requiredHistoryCellTag;
    }

    public void setRequiredHistoryCellTag(String requiredHistoryCellTag) {
        this.requiredHistoryCellTag = requiredHistoryCellTag;
    }

    public String getRequiredQuestPointCode() {
        return requiredQuestPointCode;
    }

    public void setRequiredQuestPointCode(String requiredQuestPointCode) {
        this.requiredQuestPointCode = requiredQuestPointCode;
    }

    public Long getRequiredItemId() {
        return requiredItemId;
    }

    public void setRequiredItemId(Long requiredItemId) {
        this.requiredItemId = requiredItemId;
    }

    public String getRequiredItemCategory() {
        return requiredItemCategory;
    }

    public void setRequiredItemCategory(String requiredItemCategory) {
        this.requiredItemCategory = requiredItemCategory;
    }

    public Integer getRequiredCoinCost() {
        return requiredCoinCost;
    }

    public void setRequiredCoinCost(Integer requiredCoinCost) {
        this.requiredCoinCost = requiredCoinCost;
    }

    public Integer getRequiredSocialCost() {
        return requiredSocialCost;
    }

    public void setRequiredSocialCost(Integer requiredSocialCost) {
        this.requiredSocialCost = requiredSocialCost;
    }

    public Integer getRequiredPrestigeCost() {
        return requiredPrestigeCost;
    }

    public void setRequiredPrestigeCost(Integer requiredPrestigeCost) {
        this.requiredPrestigeCost = requiredPrestigeCost;
    }

    public String getRequiredPartnerMode() {
        return requiredPartnerMode;
    }

    public void setRequiredPartnerMode(String requiredPartnerMode) {
        this.requiredPartnerMode = requiredPartnerMode;
    }

    public String getRequiredPlayerRelation() {
        return requiredPlayerRelation;
    }

    public void setRequiredPlayerRelation(String requiredPlayerRelation) {
        this.requiredPlayerRelation = requiredPlayerRelation;
    }

    public Integer getRequireFullSocial() {
        return requireFullSocial;
    }

    public void setRequireFullSocial(Integer requireFullSocial) {
        this.requireFullSocial = requireFullSocial;
    }

    public Integer getRequiredMinTurnsAfterAccept() {
        return requiredMinTurnsAfterAccept;
    }

    public void setRequiredMinTurnsAfterAccept(Integer requiredMinTurnsAfterAccept) {
        this.requiredMinTurnsAfterAccept = requiredMinTurnsAfterAccept;
    }

    public Integer getRequiredMaxTurnsAfterAccept() {
        return requiredMaxTurnsAfterAccept;
    }

    public void setRequiredMaxTurnsAfterAccept(Integer requiredMaxTurnsAfterAccept) {
        this.requiredMaxTurnsAfterAccept = requiredMaxTurnsAfterAccept;
    }

    public Integer getFailureSkipTurns() {
        return failureSkipTurns;
    }

    public void setFailureSkipTurns(Integer failureSkipTurns) {
        this.failureSkipTurns = failureSkipTurns;
    }

    public String getTargetCountDiscountAttributeType() {
        return targetCountDiscountAttributeType;
    }

    public void setTargetCountDiscountAttributeType(String targetCountDiscountAttributeType) {
        this.targetCountDiscountAttributeType = targetCountDiscountAttributeType;
    }

    public Integer getTargetCountDiscountBelowValue() {
        return targetCountDiscountBelowValue;
    }

    public void setTargetCountDiscountBelowValue(Integer targetCountDiscountBelowValue) {
        this.targetCountDiscountBelowValue = targetCountDiscountBelowValue;
    }

    public Integer getTargetCountDiscountValue() {
        return targetCountDiscountValue;
    }

    public void setTargetCountDiscountValue(Integer targetCountDiscountValue) {
        this.targetCountDiscountValue = targetCountDiscountValue;
    }

    public String getOnAcceptSpecialEffectId() {
        return onAcceptSpecialEffectId;
    }

    public void setOnAcceptSpecialEffectId(String onAcceptSpecialEffectId) {
        this.onAcceptSpecialEffectId = onAcceptSpecialEffectId;
    }

    public String getImplementationStatus() {
        return implementationStatus;
    }

    public void setImplementationStatus(String implementationStatus) {
        this.implementationStatus = implementationStatus;
    }

    public String getImplementationNote() {
        return implementationNote;
    }

    public void setImplementationNote(String implementationNote) {
        this.implementationNote = implementationNote;
    }

    public Integer getSourceRow() {
        return sourceRow;
    }

    public void setSourceRow(Integer sourceRow) {
        this.sourceRow = sourceRow;
    }

    public Integer getEnabled() {
        return enabled;
    }

    public void setEnabled(Integer enabled) {
        this.enabled = enabled;
    }
}
