package com.ariaplume.es.quest.vo;

/** 目标状态只反映已保存的结算证据，不参与任务结算。 */
public record QuestObjectiveVO(String objectiveKey, String text, boolean completed,
                               Integer currentValue, Integer requiredValue, String unit,
                               Boolean successful, boolean stateAvailable) {
}
