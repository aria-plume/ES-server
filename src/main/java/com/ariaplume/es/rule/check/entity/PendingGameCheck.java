package com.ariaplume.es.rule.check.entity;

import java.time.LocalDateTime;

public class PendingGameCheck {

    private Long id;
    private String businessType;
    private Long businessSourceId;
    private String preparationJson;
    private Long personalTurnNo;
    private Integer authorizationRound;
    private Boolean freeRerollUsed;
    private Boolean paidRerollUsed;

    public String getBusinessType() { return businessType; }
    public void setBusinessType(String value) { businessType = value; }
    public Long getBusinessSourceId() { return businessSourceId; }
    public void setBusinessSourceId(Long value) { businessSourceId = value; }
    public String getPreparationJson() { return preparationJson; }
    public void setPreparationJson(String value) { preparationJson = value; }
    public Long getPersonalTurnNo() { return personalTurnNo; }
    public void setPersonalTurnNo(Long value) { personalTurnNo = value; }
    public Integer getAuthorizationRound() { return authorizationRound; }
    public void setAuthorizationRound(Integer value) { authorizationRound = value; }
    public Boolean getFreeRerollUsed() { return freeRerollUsed; }
    public void setFreeRerollUsed(Boolean value) { freeRerollUsed = value; }
    public Boolean getPaidRerollUsed() { return paidRerollUsed; }
    public void setPaidRerollUsed(Boolean value) { paidRerollUsed = value; }
    private Long gameId;
    private Long playerId;
    private Long userId;
    private Long playerQuestId;
    private Long questId;
    private Long questPointId;
    private Long questPointCellId;
    private Long turnSeq;
    private Long stateVersion;
    private String actionType;
    private String triggerType;
    private String sourceType;
    private String attributeType;
    private Integer attributeValue;
    private Integer modifier;
    private Integer difficulty;
    private Integer diceOverride;
    private Integer socialCost;
    private Integer remainingSocial;
    private Integer attemptNo;
    private String rollType;
    private String status;
    private Boolean paidRerollRequested;
    private Boolean continueOnFailure;
    private String rewardChoice;
    private String questResolution;
    private String settlementOperationId;
    private String attemptHistory;
    private Integer submittedDice;
    private Integer effectiveDice;
    private Integer finalValue;
    private Boolean success;
    private Boolean fallbackUsed;
    private LocalDateTime expiresAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getGameId() { return gameId; }
    public void setGameId(Long gameId) { this.gameId = gameId; }
    public Long getPlayerId() { return playerId; }
    public void setPlayerId(Long playerId) { this.playerId = playerId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getPlayerQuestId() { return playerQuestId; }
    public void setPlayerQuestId(Long playerQuestId) { this.playerQuestId = playerQuestId; }
    public Long getQuestId() { return questId; }
    public void setQuestId(Long questId) { this.questId = questId; }
    public Long getQuestPointId() { return questPointId; }
    public void setQuestPointId(Long questPointId) { this.questPointId = questPointId; }
    public Long getQuestPointCellId() { return questPointCellId; }
    public void setQuestPointCellId(Long questPointCellId) { this.questPointCellId = questPointCellId; }
    public Long getTurnSeq() { return turnSeq; }
    public void setTurnSeq(Long turnSeq) { this.turnSeq = turnSeq; }
    public Long getStateVersion() { return stateVersion; }
    public void setStateVersion(Long stateVersion) { this.stateVersion = stateVersion; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public String getTriggerType() { return triggerType; }
    public void setTriggerType(String triggerType) { this.triggerType = triggerType; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getAttributeType() { return attributeType; }
    public void setAttributeType(String attributeType) { this.attributeType = attributeType; }
    public Integer getAttributeValue() { return attributeValue; }
    public void setAttributeValue(Integer attributeValue) { this.attributeValue = attributeValue; }
    public Integer getModifier() { return modifier; }
    public void setModifier(Integer modifier) { this.modifier = modifier; }
    public Integer getDifficulty() { return difficulty; }
    public void setDifficulty(Integer difficulty) { this.difficulty = difficulty; }
    public Integer getDiceOverride() { return diceOverride; }
    public void setDiceOverride(Integer diceOverride) { this.diceOverride = diceOverride; }
    public Integer getSocialCost() { return socialCost; }
    public void setSocialCost(Integer socialCost) { this.socialCost = socialCost; }
    public Integer getRemainingSocial() { return remainingSocial; }
    public void setRemainingSocial(Integer remainingSocial) { this.remainingSocial = remainingSocial; }
    public Integer getAttemptNo() { return attemptNo; }
    public void setAttemptNo(Integer attemptNo) { this.attemptNo = attemptNo; }
    public String getRollType() { return rollType; }
    public void setRollType(String rollType) { this.rollType = rollType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Boolean getPaidRerollRequested() { return paidRerollRequested; }
    public void setPaidRerollRequested(Boolean paidRerollRequested) { this.paidRerollRequested = paidRerollRequested; }
    public Boolean getContinueOnFailure() { return continueOnFailure; }
    public void setContinueOnFailure(Boolean continueOnFailure) { this.continueOnFailure = continueOnFailure; }
    public String getRewardChoice() { return rewardChoice; }
    public String getQuestResolution() { return questResolution; }
    public void setQuestResolution(String questResolution) { this.questResolution = questResolution; }
    public String getSettlementOperationId() { return settlementOperationId; }
    public void setSettlementOperationId(String settlementOperationId) { this.settlementOperationId = settlementOperationId; }
    public void setRewardChoice(String rewardChoice) { this.rewardChoice = rewardChoice; }
    public String getAttemptHistory() { return attemptHistory; }
    public String getCancellationReason() {
        if (!"CANCELLED".equals(status)) return null;
        String marker = "SYSTEM_CANCELLED:";
        String lastEntry = attemptHistory == null ? "" : attemptHistory.substring(attemptHistory.lastIndexOf('\n') + 1);
        return lastEntry.startsWith(marker) ? lastEntry.substring(marker.length()) : "LEGACY_UNSPECIFIED";
    }
    public void setAttemptHistory(String attemptHistory) { this.attemptHistory = attemptHistory; }
    public Integer getSubmittedDice() { return submittedDice; }
    public void setSubmittedDice(Integer submittedDice) { this.submittedDice = submittedDice; }
    public Integer getEffectiveDice() { return effectiveDice; }
    public void setEffectiveDice(Integer effectiveDice) { this.effectiveDice = effectiveDice; }
    public Integer getFinalValue() { return finalValue; }
    public void setFinalValue(Integer finalValue) { this.finalValue = finalValue; }
    public Boolean getSuccess() { return success; }
    public void setSuccess(Boolean success) { this.success = success; }
    public Boolean getFallbackUsed() { return fallbackUsed; }
    public void setFallbackUsed(Boolean fallbackUsed) { this.fallbackUsed = fallbackUsed; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
