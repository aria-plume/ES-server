package com.ariaplume.es.quest.service.result;

import com.ariaplume.es.quest.vo.QuestCheckResultVO;

public class QuestCheckActionResult {

    private final QuestCheckResultVO questCheck;
    private final Long questId;
    private final String resultType;
    private final boolean success;
    private final boolean progressEligible;
    private final int remainingSocial;
    private final String message;

    public QuestCheckActionResult(QuestCheckResultVO questCheck,
                                  String resultType,
                                  boolean success,
                                  int remainingSocial,
                                  String message) {
        this(questCheck, questCheck == null ? null : questCheck.getQuestId(), resultType, success, remainingSocial, message);
    }

    public QuestCheckActionResult(QuestCheckResultVO questCheck,
                                  Long questId,
                                  String resultType,
                                  boolean success,
                                  int remainingSocial,
                                  String message) {
        this(questCheck, questId, resultType, success, success, remainingSocial, message);
    }

    public QuestCheckActionResult(QuestCheckResultVO questCheck,
                                  Long questId,
                                  String resultType,
                                  boolean success,
                                  boolean progressEligible,
                                  int remainingSocial,
                                  String message) {
        this.questCheck = questCheck;
        this.questId = questId;
        this.resultType = resultType;
        this.success = success;
        this.progressEligible = progressEligible;
        this.remainingSocial = remainingSocial;
        this.message = message;
    }

    public QuestCheckResultVO getQuestCheck() {
        return questCheck;
    }

    public Long getQuestId() {
        return questId;
    }

    public String getResultType() {
        return resultType;
    }

    public boolean isSuccess() {
        return success;
    }

    public boolean isProgressEligible() {
        return progressEligible;
    }

    public int getRemainingSocial() {
        return remainingSocial;
    }

    public String getMessage() {
        return message;
    }
}
