package com.ariaplume.es.quest.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

import java.time.LocalDateTime;
import java.util.List;

public class PlayerQuestVO {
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

    private Long playerQuestId;
    private Long questId;
    private String questCode;
    private String questName;
    private String background;
    private String description;
    private String rewardText;
    private String locationText;
    private Integer difficultyLevel;
    private String checkAttributeTypes;
    private String checkAttributeTypesText;
    private String triggerType;
    private String triggerTypeText;
    private Integer progress;
    private Integer targetCount;
    private String progressMode;
    private String progressModeText;
    private String status;
    private String statusText;
    private Integer rewardCoins;
    private Integer rewardPrestige;
    private Integer rewardItemCount;
    private Long requiredCellId;
    private String requiredCellTag;
    private String requiredQuestPointCode;
    private Long requiredItemId;
    private String requiredItemCategory;
    private Integer requiredCoinCost;
    private Integer requiredSocialCost;
    private Integer requiredPrestigeCost;
    private String requiredSuccessAttributes;
    private String requiredAttributeType;
    private String requiredAttributeTypeText;
    private Integer requiredAttributeValue;
    private String completedSuccessAttributes;
    private String attemptedAttributes;

    public String getAttemptedAttributes() { return attemptedAttributes; }
    public void setAttemptedAttributes(String value) { attemptedAttributes = value; }
    private String implementationStatus;
    private String implementationStatusText;
    private String implementationNote;
    private LocalDateTime completedAt;

    public PlayerQuestVO(Long playerQuestId,
                         Long questId,
                         String questCode,
                         String questName,
                         String background,
                         String description,
                         String rewardText,
                         String locationText,
                         Integer difficultyLevel,
                         String checkAttributeTypes,
                         String triggerType,
                         Integer progress,
                         Integer targetCount,
                         String progressMode,
                         String status,
                         Integer rewardCoins,
                         Integer rewardPrestige,
                         Integer rewardItemCount,
                         Long requiredCellId,
                         String requiredCellTag,
                         String requiredQuestPointCode,
                         Long requiredItemId,
                         String requiredItemCategory,
                         Integer requiredCoinCost,
                         Integer requiredSocialCost,
                         Integer requiredPrestigeCost,
                         String requiredSuccessAttributes,
                         String requiredAttributeType,
                         Integer requiredAttributeValue,
                         String completedSuccessAttributes,
                         String implementationStatus,
                         String implementationNote,
                         LocalDateTime completedAt) {
        this.playerQuestId = playerQuestId;
        this.questId = questId;
        this.questCode = questCode;
        this.questName = questName;
        this.background = background;
        this.description = description;
        this.rewardText = rewardText;
        this.locationText = locationText;
        this.difficultyLevel = difficultyLevel;
        this.checkAttributeTypes = checkAttributeTypes;
        this.checkAttributeTypesText = ChineseTextMapper.attributeListText(checkAttributeTypes);
        this.triggerType = triggerType;
        this.triggerTypeText = ChineseTextMapper.triggerTypeText(triggerType);
        this.progress = progress;
        this.targetCount = targetCount;
        this.progressMode = progressMode;
        this.progressModeText = ChineseTextMapper.progressModeText(progressMode);
        this.status = status;
        this.statusText = ChineseTextMapper.statusText(status);
        this.rewardCoins = rewardCoins;
        this.rewardPrestige = rewardPrestige;
        this.rewardItemCount = rewardItemCount;
        this.requiredCellId = requiredCellId;
        this.requiredCellTag = requiredCellTag;
        this.requiredQuestPointCode = requiredQuestPointCode;
        this.requiredItemId = requiredItemId;
        this.requiredItemCategory = requiredItemCategory;
        this.requiredCoinCost = requiredCoinCost;
        this.requiredSocialCost = requiredSocialCost;
        this.requiredPrestigeCost = requiredPrestigeCost;
        this.requiredSuccessAttributes = requiredSuccessAttributes;
        this.requiredAttributeType = requiredAttributeType;
        this.requiredAttributeTypeText = ChineseTextMapper.attributeText(requiredAttributeType);
        this.requiredAttributeValue = requiredAttributeValue;
        this.completedSuccessAttributes = completedSuccessAttributes;
        this.implementationStatus = implementationStatus;
        this.implementationStatusText = ChineseTextMapper.statusText(implementationStatus);
        this.implementationNote = implementationNote;
        this.completedAt = completedAt;
    }

    public Long getPlayerQuestId() {
        return playerQuestId;
    }

    public Long getQuestId() {
        return questId;
    }

    public String getQuestCode() {
        return questCode;
    }

    public String getQuestName() {
        return questName;
    }

    public String getBackground() {
        return background;
    }

    public String getDescription() {
        return description;
    }

    public String getRewardText() {
        return rewardText;
    }

    public String getLocationText() {
        return locationText;
    }

    public Integer getDifficultyLevel() {
        return difficultyLevel;
    }

    public String getCheckAttributeTypes() {
        return checkAttributeTypes;
    }

    public String getCheckAttributeTypesText() {
        return checkAttributeTypesText;
    }

    public String getTriggerType() {
        return triggerType;
    }

    public String getTriggerTypeText() {
        return triggerTypeText;
    }

    public Integer getProgress() {
        return progress;
    }

    public Integer getTargetCount() {
        return targetCount;
    }

    public String getProgressMode() {
        return progressMode;
    }

    public String getProgressModeText() {
        return progressModeText;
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

    public Long getRequiredCellId() {
        return requiredCellId;
    }

    public String getRequiredCellTag() {
        return requiredCellTag;
    }

    public String getRequiredQuestPointCode() {
        return requiredQuestPointCode;
    }

    public Long getRequiredItemId() {
        return requiredItemId;
    }

    public String getRequiredItemCategory() {
        return requiredItemCategory;
    }

    public Integer getRequiredCoinCost() {
        return requiredCoinCost;
    }

    public Integer getRequiredSocialCost() {
        return requiredSocialCost;
    }

    public Integer getRequiredPrestigeCost() {
        return requiredPrestigeCost;
    }

    public String getRequiredSuccessAttributes() {
        return requiredSuccessAttributes;
    }

    public String getRequiredAttributeType() {
        return requiredAttributeType;
    }

    public String getRequiredAttributeTypeText() {
        return requiredAttributeTypeText;
    }

    public Integer getRequiredAttributeValue() {
        return requiredAttributeValue;
    }

    public String getCompletedSuccessAttributes() {
        return completedSuccessAttributes;
    }

    public String getImplementationStatus() {
        return implementationStatus;
    }

    public String getImplementationStatusText() {
        return implementationStatusText;
    }

    public String getImplementationNote() {
        return implementationNote;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }
}
