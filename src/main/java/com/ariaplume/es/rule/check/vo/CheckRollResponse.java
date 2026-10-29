package com.ariaplume.es.rule.check.vo;

import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.quest.vo.QuestUpdateVO;

import java.util.List;

public class CheckRollResponse {

    public CheckRollResponse() {
        this(null, null, null, null, List.of(), null, null, false);
    }

    private final PendingCheckVO pendingCheck;
    private final Integer submittedDice;
    private final Integer effectiveDice;
    private final CheckLogVO checkResult;
    private final List<QuestUpdateVO> questUpdates;
    private final PlayerViewResponse playerViewState;
    private final String playerFacingMessage;
    private final boolean idempotentReplay;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private com.ariaplume.es.work.vo.WorkResultVO workResult;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long partnerOfferId;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private List<String> logs;
    public com.ariaplume.es.work.vo.WorkResultVO getWorkResult() { return workResult; }
    public Long getPartnerOfferId() { return partnerOfferId; }
    public List<String> getLogs() { return logs; }
    public void setLogs(List<String> logs) { this.logs=List.copyOf(logs); }
    public void setBusinessResults(com.ariaplume.es.work.vo.WorkResultVO work,Long offer) { workResult=work;partnerOfferId=offer; }

    public CheckRollResponse(PendingCheckVO pendingCheck,
                             Integer submittedDice,
                             Integer effectiveDice,
                             CheckLogVO checkResult,
                             List<QuestUpdateVO> questUpdates,
                             PlayerViewResponse playerViewState,
                             String playerFacingMessage,
                             boolean idempotentReplay) {
        this.pendingCheck = pendingCheck;
        this.submittedDice = submittedDice;
        this.effectiveDice = effectiveDice;
        this.checkResult = checkResult;
        this.questUpdates = questUpdates;
        this.playerViewState = playerViewState;
        this.playerFacingMessage = playerFacingMessage;
        this.idempotentReplay = idempotentReplay;
    }

    public PendingCheckVO getPendingCheck() { return pendingCheck; }
    public Integer getSubmittedDice() { return submittedDice; }
    public Integer getEffectiveDice() { return effectiveDice; }
    public CheckLogVO getCheckResult() { return checkResult; }
    public List<QuestUpdateVO> getQuestUpdates() { return questUpdates; }
    public PlayerViewResponse getPlayerViewState() { return playerViewState; }
    public String getPlayerFacingMessage() { return playerFacingMessage; }
    public boolean isIdempotentReplay() { return idempotentReplay; }
}
