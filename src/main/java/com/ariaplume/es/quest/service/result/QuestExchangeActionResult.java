package com.ariaplume.es.quest.service.result;

import com.ariaplume.es.quest.vo.QuestTriggerResult;

public class QuestExchangeActionResult {

    private java.util.List<QuestActionChange> changes = java.util.List.of();
    public java.util.List<QuestActionChange> getChanges() { return changes; }
    public QuestExchangeActionResult withChanges(java.util.List<QuestActionChange> changes) {
        this.changes = java.util.List.copyOf(changes); return this;
    }

    private final QuestTriggerResult questTriggerResult;
    private final String exchangeType;
    private final Long targetPlayerId;
    private final String message;

    public QuestExchangeActionResult(QuestTriggerResult questTriggerResult,
                                     String exchangeType,
                                     Long targetPlayerId,
                                     String message) {
        this.questTriggerResult = questTriggerResult;
        this.exchangeType = exchangeType;
        this.targetPlayerId = targetPlayerId;
        this.message = message;
    }

    public QuestTriggerResult getQuestTriggerResult() {
        return questTriggerResult;
    }

    public String getExchangeType() {
        return exchangeType;
    }

    public Long getTargetPlayerId() {
        return targetPlayerId;
    }

    public String getMessage() {
        return message;
    }
}
