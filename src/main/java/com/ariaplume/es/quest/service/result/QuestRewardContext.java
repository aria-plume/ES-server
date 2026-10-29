package com.ariaplume.es.quest.service.result;

import com.ariaplume.es.game.vo.CheckLogVO;

public class QuestRewardContext {

    private final Integer checkFinalValue;
    private final Integer checkDifficulty;
    private final String checkAttributeType;
    private final Integer checkDice;
    private final Boolean checkSuccess;
    private final Integer progressAmount;
    private final String rewardChoice;
    private Integer conditionSocialPoints;

    // 决斗已经支付满社交，条件校验保留支付前依据，资源落库必须使用支付后的最新值。
    public QuestRewardContext withConditionSocialPoints(Integer value) {
        this.conditionSocialPoints = value;
        return this;
    }

    public Integer getConditionSocialPoints() { return conditionSocialPoints; }

    public QuestRewardContext(Integer checkFinalValue,
                              Integer checkDifficulty,
                              String checkAttributeType) {
        this(checkFinalValue, checkDifficulty, checkAttributeType, null);
    }

    public QuestRewardContext(Integer checkFinalValue,
                              Integer checkDifficulty,
                              String checkAttributeType,
                              Integer checkDice) {
        this(checkFinalValue, checkDifficulty, checkAttributeType, checkDice, null);
    }

    public QuestRewardContext(Integer checkFinalValue,
                              Integer checkDifficulty,
                              String checkAttributeType,
                              Integer checkDice,
                              Boolean checkSuccess) {
        this(checkFinalValue, checkDifficulty, checkAttributeType, checkDice, checkSuccess, null);
    }

    public QuestRewardContext(Integer progressAmount) {
        this(null, null, null, null, null, progressAmount, null);
    }

    public QuestRewardContext(Integer progressAmount, String rewardChoice) {
        this(null, null, null, null, null, progressAmount, rewardChoice);
    }

    public QuestRewardContext(Integer checkFinalValue,
                              Integer checkDifficulty,
                              String checkAttributeType,
                              Integer checkDice,
                              Boolean checkSuccess,
                              Integer progressAmount) {
        this(checkFinalValue, checkDifficulty, checkAttributeType, checkDice, checkSuccess, progressAmount, null);
    }

    public QuestRewardContext(Integer checkFinalValue,
                              Integer checkDifficulty,
                              String checkAttributeType,
                              Integer checkDice,
                              Boolean checkSuccess,
                              Integer progressAmount,
                              String rewardChoice) {
        this.checkFinalValue = checkFinalValue;
        this.checkDifficulty = checkDifficulty;
        this.checkAttributeType = checkAttributeType;
        this.checkDice = checkDice;
        this.checkSuccess = checkSuccess;
        this.progressAmount = progressAmount;
        this.rewardChoice = rewardChoice;
    }

    public static QuestRewardContext fromCheckLog(CheckLogVO checkLog) {
        return fromCheckLog(checkLog, null);
    }

    public static QuestRewardContext fromCheckLog(CheckLogVO checkLog, String rewardChoice) {
        if (checkLog == null) {
            return rewardChoice == null ? null : new QuestRewardContext(null, rewardChoice);
        }
        return new QuestRewardContext(
                checkLog.getFinalValue(),
                checkLog.getDifficulty(),
                checkLog.getAttributeType(),
                checkLog.getDice(),
                checkLog.getSuccess(),
                null,
                rewardChoice
        );
    }

    public Integer getCheckFinalValue() {
        return checkFinalValue;
    }

    public Integer getCheckDifficulty() {
        return checkDifficulty;
    }

    public String getCheckAttributeType() {
        return checkAttributeType;
    }

    public Integer getCheckDice() {
        return checkDice;
    }

    public Boolean getCheckSuccess() {
        return checkSuccess;
    }

    public Integer getProgressAmount() {
        return progressAmount;
    }

    public String getRewardChoice() {
        return rewardChoice;
    }
}
