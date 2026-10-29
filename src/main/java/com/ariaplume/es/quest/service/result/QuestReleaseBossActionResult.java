package com.ariaplume.es.quest.service.result;

import com.ariaplume.es.boss.vo.GameBossVO;
import com.ariaplume.es.quest.vo.QuestTriggerResult;

import java.util.List;

public class QuestReleaseBossActionResult {

    private final QuestTriggerResult questTriggerResult;
    private final GameBossVO boss;
    private final List<String> effectLogs;
    private final String message;

    public QuestReleaseBossActionResult(QuestTriggerResult questTriggerResult,
                                        GameBossVO boss,
                                        List<String> effectLogs,
                                        String message) {
        this.questTriggerResult = questTriggerResult;
        this.boss = boss;
        this.effectLogs = effectLogs;
        this.message = message;
    }

    public QuestTriggerResult getQuestTriggerResult() {
        return questTriggerResult;
    }

    public GameBossVO getBoss() {
        return boss;
    }

    public List<String> getEffectLogs() {
        return effectLogs;
    }

    public String getMessage() {
        return message;
    }
}
