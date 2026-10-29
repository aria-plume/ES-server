package com.ariaplume.es.quest.service.result;

public class QuestRefreshResult {

    private java.util.List<QuestActionChange> changes = java.util.List.of();
    public java.util.List<QuestActionChange> getChanges() { return changes; }
    public QuestRefreshResult withChanges(java.util.List<QuestActionChange> changes) {
        this.changes = java.util.List.copyOf(changes); return this;
    }

    private final int socialAfter;
    private final String message;

    public QuestRefreshResult(int socialAfter, String message) {
        this.socialAfter = socialAfter;
        this.message = message;
    }

    public int getSocialAfter() {
        return socialAfter;
    }

    public String getMessage() {
        return message;
    }
}
