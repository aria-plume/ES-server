package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.attribute.AttributeCalculator;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 只校验四张已核定的原模板，不改公共配置或给旧局补牌。
public final class EngineTheftItemRules {
    private EngineTheftItemRules() { }
    public static final Map<Long,String> EFFECTS=Map.of(1001L,"TALISMAN_STEAL_CHECK_PLUS_2",1002L,"BLACK_STONE_STEAL_DISABLE_TARGET",1021L,"MASK_STEAL_FAIL_CANCEL_PENALTY",1028L,"BOW_MIND_GTE_5_UNTARGETABLE");
    public static void verify(Map<String,Object> item) {
        long id=n(item,"id");boolean mask=id==1021;
        if(!EFFECTS.containsKey(id))throw new IllegalArgumentException("不是本批道具");
        if(!Objects.equals(EFFECTS.get(id),s(item,"special_effect_id")) || !Objects.equals(mask?"CONSUMABLE":"EQUIPMENT",s(item,"item_type")) || !"SHOP".equals(s(item,"deck_type")))fail(id);
        for(var e:Map.of("buy_price",mask?1:3,"sell_price",mask?0:2,"deck_copy_count",2,"purchasable",1,"enabled",1).entrySet())if(!(item.get(e.getKey()) instanceof Number) || n(item,e.getKey())!=e.getValue())fail(id);
        for(String key:AttributeCalculator.KEYS)if(!(item.get("attr_"+key+"_delta") instanceof Number) || n(item,"attr_"+key+"_delta")!=(key.equals("mind")?(mask?0:id==1028?1:-1):0))fail(id);
        for(String key:List.of("attribute_duration_type","attribute_duration_value","effect_type","effect_attribute","effect_value","effect_config"))if(item.get(key)!=null)fail(id);
    }
    private static void fail(long id){throw new BusinessException(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,id+"偷窃道具配置与核定规则不符");}
}
