package com.ariaplume.es.quest.vo;

import java.util.List;

public class QuestTriggerResult {

    private Integer coinsAfter;
    private Integer prestigeAfter;
    private List<QuestUpdateVO> questUpdates;
    private List<String> logs;

    public QuestTriggerResult(Integer coinsAfter,
                              Integer prestigeAfter,
                              List<QuestUpdateVO> questUpdates,
                              List<String> logs) {
        this.coinsAfter = coinsAfter;
        this.prestigeAfter = prestigeAfter;
        this.questUpdates = questUpdates;
        this.logs = logs;
    }

    public Integer getCoinsAfter() {
        return coinsAfter;
    }

    public Integer getPrestigeAfter() {
        return prestigeAfter;
    }

    public List<QuestUpdateVO> getQuestUpdates() {
        return questUpdates;
    }

    public List<String> getLogs() {
        return logs;
    }
}
