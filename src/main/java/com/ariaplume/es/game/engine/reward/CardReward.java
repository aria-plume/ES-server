package com.ariaplume.es.game.engine.reward;

// 卡牌份数与每份候选数分开；实际数量在抽取/领取前未知，不能标成已到账。
public record CardReward(Kind kind,int quantity,int candidateCount,Delivery delivery,Long configId,String source,Long sourceId,Integer actualCount) {
    public enum Kind {ITEM,PARTNER,QUEST,INVESTIGATION}
    public enum Delivery {RANDOM,SPECIFIED,CHOICE}
    public CardReward {
        if(kind==null || delivery==null || quantity<0 || candidateCount<0 || source==null || source.isBlank() || sourceId!=null && sourceId<=0 || configId!=null && configId<=0 || actualCount!=null && (actualCount<0 || actualCount>quantity))throw new IllegalArgumentException("卡牌奖励规则损坏");
        if(delivery==Delivery.SPECIFIED && configId==null || delivery==Delivery.CHOICE && quantity>0 && candidateCount<1)throw new IllegalArgumentException("卡牌奖励缺少指定配置或候选数量");
    }
    public void requireEnabledDelivery(){if((kind!=Kind.ITEM && !(kind==Kind.PARTNER && delivery==Delivery.RANDOM)) || delivery==Delivery.SPECIFIED || configId!=null)throw new IllegalArgumentException("该卡牌奖励兑现尚未开放："+kind+"/"+delivery);}
}
