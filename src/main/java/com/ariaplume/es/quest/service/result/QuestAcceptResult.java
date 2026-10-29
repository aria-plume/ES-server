package com.ariaplume.es.quest.service.result;

import com.ariaplume.es.quest.vo.QuestUpdateVO;

public class QuestAcceptResult {

    private final QuestUpdateVO questUpdate;
    private final String message;

    public QuestAcceptResult(QuestUpdateVO questUpdate, String message) {
        this.questUpdate = questUpdate;
        this.message = message;
    }

    public QuestUpdateVO getQuestUpdate() {
        return questUpdate;
    }

    public String getMessage() {
        return message;
    }
}
