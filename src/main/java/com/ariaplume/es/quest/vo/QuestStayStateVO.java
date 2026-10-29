package com.ariaplume.es.quest.vo;

// 仅展示服务端持久化资格；客户端不得自行计数或清零。
public record QuestStayStateVO(long targetCellId,long acceptedPersonalTurn,long currentPersonalTurn,
                               long observedPersonalTurn,long entryCellId,boolean eligibleThisTurn,
                               String eligibilityReason,Long lastCountedPersonalTurn,long lastProcessedEndPersonalTurn) { }
