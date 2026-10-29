package com.ariaplume.es.game.vo;

import java.util.Map;

/** 只读生效快照，个人回合范围含首尾；客户端不负责推进或失效。 */
public record ItemAttributeEffectVO(long effectId,Long itemId,Long playerItemId,Long gameItemCardId,
                                    String operationId,String durationBasis,long startsPersonalTurn,
                                    Long expiresPersonalTurn,long currentPersonalTurn,String status,
                                    boolean effective,Map<String,Integer> attributes) { }
