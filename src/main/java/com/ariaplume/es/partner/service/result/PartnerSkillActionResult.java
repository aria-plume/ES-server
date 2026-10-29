package com.ariaplume.es.partner.service.result;

import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.quest.vo.QuestUpdateVO;

import java.util.List;

public class PartnerSkillActionResult {

    private final Integer coinsAfter;
    private final Integer prestigeAfter;
    private final Integer socialAfter;
    private final CheckLogVO checkLog;
    private final List<QuestUpdateVO> questUpdates;
    private final List<String> logs;

    public PartnerSkillActionResult(Integer coinsAfter,
                                    Integer prestigeAfter,
                                    Integer socialAfter,
                                    CheckLogVO checkLog,
                                    List<QuestUpdateVO> questUpdates,
                                    List<String> logs) {
        this.coinsAfter = coinsAfter;
        this.prestigeAfter = prestigeAfter;
        this.socialAfter = socialAfter;
        this.checkLog = checkLog;
        this.questUpdates = questUpdates;
        this.logs = logs;
    }

    public Integer getCoinsAfter() {
        return coinsAfter;
    }

    public Integer getPrestigeAfter() {
        return prestigeAfter;
    }

    public Integer getSocialAfter() {
        return socialAfter;
    }

    public CheckLogVO getCheckLog() {
        return checkLog;
    }

    public List<QuestUpdateVO> getQuestUpdates() {
        return questUpdates;
    }

    public List<String> getLogs() {
        return logs;
    }
}
