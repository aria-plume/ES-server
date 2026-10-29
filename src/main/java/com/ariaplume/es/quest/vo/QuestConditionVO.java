package com.ariaplume.es.quest.vo;

/** 当前执行条件可以失效，与永久行为目标分别展示。 */
public record QuestConditionVO(String conditionKey, String text, boolean satisfied) {
}
