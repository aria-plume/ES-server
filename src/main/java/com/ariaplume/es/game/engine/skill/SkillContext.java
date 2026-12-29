package com.ariaplume.es.game.engine.skill;
import java.util.*;
// 同步计算不保存客户端资格，禁用范围只属于当前判定。
public record SkillContext(long game,long player,Timing timing,Map<String,Object> data,Set<Long> excludedPartners) {
    public enum Timing { QUEST_REWARD,WORK_REWARD,REWARD,RECRUIT_COUNT,RECRUIT_COST,ATTRIBUTES,MEMBER_ATTRIBUTES,CAPACITY,ACTION_ELIGIBILITY,FACT,BOND_START,REROLL }
    public SkillContext {data=Collections.unmodifiableMap(new LinkedHashMap<>(data));excludedPartners=Set.copyOf(excludedPartners);}
    public static SkillContext of(long g,long p,Timing t,Map<String,Object> d){return new SkillContext(g,p,t,d,Set.of());}
}
