package com.ariaplume.es.quest.event;

public class QuestEventObjective {
    private Long objectiveId;
    private Long playerQuestId;
    private Long questId;
    private String questCode;
    private String triggerType;
    private String requiredResultType;
    private String requiredCellTag;
    private String requiredObjectType;
    private String requiredObjectCode;
    private Integer targetCount;

    public Long getObjectiveId() { return objectiveId; }
    public void setObjectiveId(Long objectiveId) { this.objectiveId = objectiveId; }
    public Long getPlayerQuestId() { return playerQuestId; }
    public void setPlayerQuestId(Long playerQuestId) { this.playerQuestId = playerQuestId; }
    public Long getQuestId() { return questId; }
    public void setQuestId(Long questId) { this.questId = questId; }
    public String getQuestCode() { return questCode; }
    public void setQuestCode(String questCode) { this.questCode = questCode; }
    public String getTriggerType() { return triggerType; }
    public void setTriggerType(String triggerType) { this.triggerType = triggerType; }
    public String getRequiredResultType() { return requiredResultType; }
    public void setRequiredResultType(String requiredResultType) { this.requiredResultType = requiredResultType; }
    public String getRequiredCellTag() { return requiredCellTag; }
    public void setRequiredCellTag(String requiredCellTag) { this.requiredCellTag = requiredCellTag; }
    public String getRequiredObjectType() { return requiredObjectType; }
    public void setRequiredObjectType(String requiredObjectType) { this.requiredObjectType = requiredObjectType; }
    public String getRequiredObjectCode() { return requiredObjectCode; }
    public void setRequiredObjectCode(String requiredObjectCode) { this.requiredObjectCode = requiredObjectCode; }
    public Integer getTargetCount() { return targetCount; }
    public void setTargetCount(Integer targetCount) { this.targetCount = targetCount; }
}
