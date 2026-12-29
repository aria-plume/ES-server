package com.ariaplume.es.quest.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

import java.util.Collections;
import java.util.List;

public class QuestUpdateVO {
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private QuestSubmissionVO submission;
    public QuestSubmissionVO getSubmission(){return submission;}
    public void setSubmission(QuestSubmissionVO value){submission=value;}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private QuestStayStateVO stayState;
    public QuestStayStateVO getStayState(){return stayState;}
    public void setStayState(QuestStayStateVO value){stayState=value;}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private List<QuestCheckAttributeVO> checkAttributes;
    public List<QuestCheckAttributeVO> getCheckAttributes(){return checkAttributes;}
    public void setCheckAttributes(List<QuestCheckAttributeVO> value){checkAttributes=value;}

    private List<QuestObjectiveVO> objectives = List.of();
    private List<QuestConditionVO> conditions = List.of();
    private String objectivesStatus = "UNAVAILABLE";
    private List<String> objectiveNotes = List.of("尚未加载目标展示证据");
    private ContinuousQuestVO continuousTask;
    private boolean stateSnapshot;

    public boolean isStateSnapshot() { return stateSnapshot; }
    public void markStateSnapshot() { stateSnapshot = true; }

    public void applyPresentation(QuestObjectivePresentation view) {
        objectives = view.objectives();
        conditions = view.conditions();
        objectivesStatus = view.objectivesStatus();
        objectiveNotes = view.objectiveNotes();
        continuousTask = view.continuousTask();
    }

    public List<QuestObjectiveVO> getObjectives() { return objectives; }
    public List<QuestConditionVO> getConditions() { return conditions; }
    public String getObjectivesStatus() { return objectivesStatus; }
    public List<String> getObjectiveNotes() { return objectiveNotes; }
    public ContinuousQuestVO getContinuousTask() { return continuousTask; }

    public QuestUpdateVO() {
    }

    private Long playerQuestId;
    private Long questId;
    private String questName;
    private Integer progress;
    private Integer targetCount;
    private String status;
    private String statusText;
    private Integer rewardCoins;
    private Integer rewardPrestige;
    private Integer rewardItemCount;
    private List<String> rewardItemNames;

    public QuestUpdateVO(Long playerQuestId,
                         Long questId,
                         String questName,
                         Integer progress,
                         Integer targetCount,
                         String status,
                         Integer rewardCoins,
                         Integer rewardPrestige) {
        this(
                playerQuestId,
                questId,
                questName,
                progress,
                targetCount,
                status,
                rewardCoins,
                rewardPrestige,
                0,
                Collections.emptyList()
        );
    }

    public QuestUpdateVO(Long playerQuestId,
                         Long questId,
                         String questName,
                         Integer progress,
                         Integer targetCount,
                         String status,
                         Integer rewardCoins,
                         Integer rewardPrestige,
                         Integer rewardItemCount,
                         List<String> rewardItemNames) {
        this.playerQuestId = playerQuestId;
        this.questId = questId;
        this.questName = questName;
        this.progress = progress;
        this.targetCount = targetCount;
        this.status = status;
        this.statusText = ChineseTextMapper.statusText(status);
        this.rewardCoins = rewardCoins;
        this.rewardPrestige = rewardPrestige;
        this.rewardItemCount = rewardItemCount;
        this.rewardItemNames = rewardItemNames == null ? Collections.emptyList() : rewardItemNames;
    }

    public Long getPlayerQuestId() {
        return playerQuestId;
    }

    public Long getQuestId() {
        return questId;
    }

    public String getQuestName() {
        return questName;
    }

    public Integer getProgress() {
        return progress;
    }

    public Integer getTargetCount() {
        return targetCount;
    }

    public String getStatus() {
        return status;
    }

    public String getStatusText() {
        return statusText;
    }

    public Integer getRewardCoins() {
        return rewardCoins;
    }

    public Integer getRewardPrestige() {
        return rewardPrestige;
    }

    public Integer getRewardItemCount() {
        return rewardItemCount;
    }

    public List<String> getRewardItemNames() {
        return rewardItemNames;
    }
}
