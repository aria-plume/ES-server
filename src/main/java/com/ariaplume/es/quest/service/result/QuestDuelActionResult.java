package com.ariaplume.es.quest.service.result;

import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.quest.vo.QuestTriggerResult;

public class QuestDuelActionResult {

    private final QuestTriggerResult questTriggerResult;
    private final CheckLogVO attackerCheckLog;
    private final CheckLogVO defenderCheckLog;
    private final boolean success;
    private final int stolenPrestige;
    private final Integer attackerPrestigeAfter;
    private final Integer defenderPrestigeAfter;
    private final Long targetPlayerId;
    private final String message;

    public QuestDuelActionResult(QuestTriggerResult questTriggerResult,
                                 CheckLogVO attackerCheckLog,
                                 CheckLogVO defenderCheckLog,
                                 boolean success,
                                 int stolenPrestige,
                                 Integer attackerPrestigeAfter,
                                 Integer defenderPrestigeAfter,
                                 Long targetPlayerId,
                                 String message) {
        this.questTriggerResult = questTriggerResult;
        this.attackerCheckLog = attackerCheckLog;
        this.defenderCheckLog = defenderCheckLog;
        this.success = success;
        this.stolenPrestige = stolenPrestige;
        this.attackerPrestigeAfter = attackerPrestigeAfter;
        this.defenderPrestigeAfter = defenderPrestigeAfter;
        this.targetPlayerId = targetPlayerId;
        this.message = message;
    }

    public QuestTriggerResult getQuestTriggerResult() {
        return questTriggerResult;
    }

    public CheckLogVO getAttackerCheckLog() {
        return attackerCheckLog;
    }

    public CheckLogVO getDefenderCheckLog() {
        return defenderCheckLog;
    }

    public boolean isSuccess() {
        return success;
    }

    public int getStolenPrestige() {
        return stolenPrestige;
    }

    public Integer getAttackerPrestigeAfter() {
        return attackerPrestigeAfter;
    }

    public Integer getDefenderPrestigeAfter() {
        return defenderPrestigeAfter;
    }

    public Long getTargetPlayerId() {
        return targetPlayerId;
    }

    public String getMessage() {
        return message;
    }
}
