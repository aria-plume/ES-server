package com.ariaplume.es.quest.service.result;

import com.ariaplume.es.quest.vo.QuestTriggerResult;

public class QuestPayResourceActionResult {

    private java.util.List<QuestActionChange> changes = java.util.List.of();
    public java.util.List<QuestActionChange> getChanges() { return changes; }
    public QuestPayResourceActionResult withChanges(java.util.List<QuestActionChange> changes) {
        this.changes = java.util.List.copyOf(changes); return this;
    }

    private final QuestTriggerResult questTriggerResult;
    private final Integer paidCoins;
    private final Integer paidSocial;
    private final Integer coinsAfterPayment;
    private final Integer socialAfterPayment;
    private final String message;

    public QuestPayResourceActionResult(QuestTriggerResult questTriggerResult,
                                        Integer paidCoins,
                                        Integer paidSocial,
                                        Integer coinsAfterPayment,
                                        Integer socialAfterPayment,
                                        String message) {
        this.questTriggerResult = questTriggerResult;
        this.paidCoins = paidCoins;
        this.paidSocial = paidSocial;
        this.coinsAfterPayment = coinsAfterPayment;
        this.socialAfterPayment = socialAfterPayment;
        this.message = message;
    }

    public QuestTriggerResult getQuestTriggerResult() {
        return questTriggerResult;
    }

    public Integer getPaidCoins() {
        return paidCoins;
    }

    public Integer getPaidSocial() {
        return paidSocial;
    }

    public Integer getCoinsAfterPayment() {
        return coinsAfterPayment;
    }

    public Integer getSocialAfterPayment() {
        return socialAfterPayment;
    }

    public String getMessage() {
        return message;
    }
}
