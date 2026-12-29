package com.ariaplume.es.game.vo;

// 仅暴露本批数量及不足结果，不包含隐藏牌序或其他玩家的私有候选身份。
public record DeckDrawResultVO(String drawBatchId,String deckType,String source,int requestedCount,int actualCount,
                               boolean shortage,String shortageCode,String message) { }
