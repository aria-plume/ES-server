package com.ariaplume.es.quest.vo;

import com.ariaplume.es.game.vo.CheckLogVO;

public class QuestCheckResultVO {

    private Long questPointId;
    private Long cellId;
    private String pointName;
    private Long questId;
    private String questName;
    private Integer socialCost;
    private Integer remainingSocial;
    private CheckLogVO checkLog;

    public QuestCheckResultVO(Long questPointId,
                              Long cellId,
                              String pointName,
                              Integer socialCost,
                              Integer remainingSocial,
                              CheckLogVO checkLog) {
        this(questPointId, cellId, pointName, null, null, socialCost, remainingSocial, checkLog);
    }

    public QuestCheckResultVO(Long questPointId,
                              Long cellId,
                              String pointName,
                              Long questId,
                              String questName,
                              Integer socialCost,
                              Integer remainingSocial,
                              CheckLogVO checkLog) {
        this.questPointId = questPointId;
        this.cellId = cellId;
        this.pointName = pointName;
        this.questId = questId;
        this.questName = questName;
        this.socialCost = socialCost;
        this.remainingSocial = remainingSocial;
        this.checkLog = checkLog;
    }

    public Long getQuestPointId() {
        return questPointId;
    }

    public Long getCellId() {
        return cellId;
    }

    public String getPointName() {
        return pointName;
    }

    public Long getQuestId() {
        return questId;
    }

    public String getQuestName() {
        return questName;
    }

    public Integer getSocialCost() {
        return socialCost;
    }

    public Integer getRemainingSocial() {
        return remainingSocial;
    }

    public CheckLogVO getCheckLog() {
        return checkLog;
    }
}
