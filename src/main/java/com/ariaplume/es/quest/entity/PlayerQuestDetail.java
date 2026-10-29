package com.ariaplume.es.quest.entity;

import java.time.LocalDateTime;

public class PlayerQuestDetail {

    private Long playerQuestId;
    private Long questId;
    private String questCode;
    private String questName;
    private String background;
    private String description;
    private String rewardText;
    private String locationText;
    private Integer difficultyLevel;
    private String checkAttributeTypes;
    private String triggerType;
    private Integer progress;
    private Integer targetCount;
    private String progressMode;
    private String status;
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
    private String requiredSuccessAttributes;
    private String requiredPlayerRelation;
    private Integer requiredCheckFinalValue;
    private String requiredAttributeType;
    private Integer requiredAttributeValue;
    private String requiredHistoryCellTag;
    private Integer requiredMinTurnsAfterAccept;
    private Integer requiredMaxTurnsAfterAccept;
    private Integer failureSkipTurns;
    private String targetCountDiscountAttributeType;
    private Integer targetCountDiscountBelowValue;
    private Integer targetCountDiscountValue;
    private Integer acceptedRound;
    private Long acceptedTurnSeq;
    private String completedSuccessAttributes;
    private String attemptedAttributes;

    public String getAttemptedAttributes() { return attemptedAttributes; }
    public void setAttemptedAttributes(String attemptedAttributes) { this.attemptedAttributes = attemptedAttributes; }
    private String implementationStatus;
    private String implementationNote;
    private LocalDateTime completedAt;

    public Long getPlayerQuestId() {
        return playerQuestId;
    }

    public void setPlayerQuestId(Long playerQuestId) {
        this.playerQuestId = playerQuestId;
    }

    public Long getQuestId() {
        return questId;
    }

    public void setQuestId(Long questId) {
        this.questId = questId;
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

    public Integer getProgress() {
        return progress;
    }

    public void setProgress(Integer progress) {
        this.progress = progress;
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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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

    public String getRequiredSuccessAttributes() {
        return requiredSuccessAttributes;
    }

    public void setRequiredSuccessAttributes(String requiredSuccessAttributes) {
        this.requiredSuccessAttributes = requiredSuccessAttributes;
    }

    public String getRequiredPlayerRelation() {
        return requiredPlayerRelation;
    }

    public void setRequiredPlayerRelation(String requiredPlayerRelation) {
        this.requiredPlayerRelation = requiredPlayerRelation;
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

    public String getRequiredHistoryCellTag() {
        return requiredHistoryCellTag;
    }

    public void setRequiredHistoryCellTag(String requiredHistoryCellTag) {
        this.requiredHistoryCellTag = requiredHistoryCellTag;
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

    public Integer getAcceptedRound() {
        return acceptedRound;
    }

    public void setAcceptedRound(Integer acceptedRound) {
        this.acceptedRound = acceptedRound;
    }

    public Long getAcceptedTurnSeq() {
        return acceptedTurnSeq;
    }

    public void setAcceptedTurnSeq(Long acceptedTurnSeq) {
        this.acceptedTurnSeq = acceptedTurnSeq;
    }

    public String getCompletedSuccessAttributes() {
        return completedSuccessAttributes;
    }

    public void setCompletedSuccessAttributes(String completedSuccessAttributes) {
        this.completedSuccessAttributes = completedSuccessAttributes;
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

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }
}
