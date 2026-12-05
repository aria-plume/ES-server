package com.ariaplume.es.rule.condition;

import com.ariaplume.es.map.entity.MapEdge;
import java.util.function.BooleanSupplier;
import java.util.function.LongPredicate;

// 共用旧通行条件，只把能力与持牌的数据来源交给调用方，不新增道路解释。
public final class MapEdgeConditions {
    private MapEdgeConditions() { }

    public static ConditionCheckResult check(MapEdge edge,BooleanSupplier everfreeImmune,LongPredicate ownsItem) {
        if(edge==null)return ConditionCheckResult.passed();
        String ability=edge.getRequiredAbility();
        if(ability!=null && "EVERFREE".equalsIgnoreCase(ability.trim()) && !everfreeImmune.getAsBoolean())
            return ConditionCheckResult.failed("passing this edge requires Everfree immunity");
        if(edge.getRequiredItemId()!=null && !ownsItem.test(edge.getRequiredItemId()))
            return ConditionCheckResult.failed("passing this edge requires item id "+edge.getRequiredItemId());
        return ConditionCheckResult.passed();
    }
}
