package com.ariaplume.es.quest.vo;

import java.util.List;

public record QuestObjectivePresentation(List<QuestObjectiveVO> objectives,
                                         List<QuestConditionVO> conditions,
                                         String objectivesStatus, List<String> objectiveNotes,
                                         ContinuousQuestVO continuousTask) {
    public QuestObjectivePresentation(List<QuestObjectiveVO> objectives, List<QuestConditionVO> conditions,
                                     String objectivesStatus, List<String> objectiveNotes) {
        this(objectives, conditions, objectivesStatus, objectiveNotes, null);
    }
    public QuestObjectivePresentation {
        objectives = List.copyOf(objectives);
        conditions = List.copyOf(conditions);
        objectiveNotes = List.copyOf(objectiveNotes);
    }
}
