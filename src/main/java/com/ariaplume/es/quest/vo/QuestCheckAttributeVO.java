package com.ariaplume.es.quest.vo;

// eligible只表示目标尚可选择；available额外校验当前回合、地点、费用及阻塞。
public record QuestCheckAttributeVO(String attributeType,boolean completed,boolean eligible,boolean available,String unavailableReason) { }
