package com.ariaplume.es.game.engine.skill;
import java.util.*;
// 扩展来源仍走同一同步分发；实现只返回计算，不独立落账。
public interface SkillEffectProvider {
    record Invocation(String effectId,String sourceType,long sourceId,int priority,java.util.function.Supplier<SkillResult> handler){}
    List<Invocation> registrations(SkillContext context);
}
