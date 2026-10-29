package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.attribute.AttributeCalculator;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 只规范化已核定的1017，不把其他ROUND卡牌解释成个人回合。
public final class EngineItemRules {
    private EngineItemRules() { }
    public static Map<String,Object> freezePotion(Map<String,Object> source) {
        verifyValues(source);
        if(!Set.of("ROUND","TURN").contains(Objects.toString(source.get("attribute_duration_type"),"")))fail("源持续类型不支持");
        var result=new LinkedHashMap<>(source);
        result.put("source_attribute_duration_type",source.get("attribute_duration_type"));
        result.put("attribute_duration_type","TURN");
        result.put("duration_basis","PERSONAL_TURN");result.put("includes_use_turn",true);
        result.put("duration_rule","POTION_PERSONAL_TURNS_V1");
        return result;
    }
    public static void verifyPotion(Map<String,Object> config) {
        verifyValues(config);
        if(!"TURN".equals(s(config,"attribute_duration_type")) || !"PERSONAL_TURN".equals(s(config,"duration_basis"))
                || !Boolean.TRUE.equals(config.get("includes_use_turn")) || !"POTION_PERSONAL_TURNS_V1".equals(s(config,"duration_rule"))
                || !Set.of("ROUND","TURN").contains(Objects.toString(config.get("source_attribute_duration_type"),"")))fail("本局个人回合语义快照缺失或损坏");
    }
    private static void verifyValues(Map<String,Object> config) {
        for(String key:AttributeCalculator.KEYS)if(!equalsNumber(config.get("attr_"+key+"_delta"),1))fail("六维增量必须各为1："+key);
        for(var expected:Map.of("id",1017,"attribute_duration_value",2,"buy_price",2,"sell_price",1,"deck_copy_count",2,"purchasable",1,"enabled",1).entrySet())
            if(!equalsNumber(config.get(expected.getKey()),expected.getValue()))fail("配置数值不符："+expected.getKey());
        if(!"CONSUMABLE".equals(s(config,"item_type")) || !"SHOP".equals(s(config,"deck_type")))fail("须为商店消耗品");
        for(String key:List.of("special_effect_id","effect_type","effect_attribute","effect_value"))if(config.get(key)!=null)fail("存在未核定附加效果："+key);
        if(config.get("effect_config")!=null && !"TEAM_ALL_ATTRIBUTES:+1:DURATION_2_ROUNDS".equals(s(config,"effect_config")))fail("未知旧效果配置");
    }
    private static boolean equalsNumber(Object value,int expected) {
        return value instanceof Number n && new java.math.BigDecimal(n.toString()).compareTo(java.math.BigDecimal.valueOf(expected))==0;
    }
    private static void fail(String reason){throw new BusinessException(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,"1017药剂配置错误："+reason);}
}
