package com.ariaplume.es.investigation.service.result;

import com.ariaplume.es.investigation.vo.InvestigationResultVO;
import com.ariaplume.es.quest.vo.QuestUpdateVO;

import java.util.Collections;
import java.util.List;

public class InvestigationActionResult {

    private final InvestigationResultVO investigation;
    private final String resultType;
    private final int remainingSocial;
    private final String message;
    private final List<QuestUpdateVO> questUpdates;
    private final List<String> logs;

    public InvestigationActionResult(InvestigationResultVO investigation,
                                     String resultType,
                                     int remainingSocial,
                                     String message) {
        this(investigation, resultType, remainingSocial, message, Collections.emptyList(), Collections.emptyList());
    }

    public InvestigationActionResult(InvestigationResultVO investigation,
                                     String resultType,
                                     int remainingSocial,
                                     String message,
                                     List<QuestUpdateVO> questUpdates,
                                     List<String> logs) {
        this.investigation = investigation;
        this.resultType = resultType;
        this.remainingSocial = remainingSocial;
        this.message = message;
        this.questUpdates = questUpdates == null ? Collections.emptyList() : questUpdates;
        this.logs = logs == null ? Collections.emptyList() : logs;
    }

    public InvestigationResultVO getInvestigation() {
        return investigation;
    }

    public String getResultType() {
        return resultType;
    }

    public int getRemainingSocial() {
        return remainingSocial;
    }

    public String getMessage() {
        return message;
    }

    public List<QuestUpdateVO> getQuestUpdates() {
        return questUpdates;
    }

    public List<String> getLogs() {
        return logs;
    }
}
