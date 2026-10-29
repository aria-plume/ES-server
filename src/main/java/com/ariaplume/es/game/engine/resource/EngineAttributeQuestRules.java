package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 只核定049的结构化规则；目标持久化和结算仍由统一引擎执行。
public final class EngineAttributeQuestRules {
    public static final String CODE="OFFICIAL_QUEST_049";
    public static final List<String> ATTRIBUTES=List.of("SPEED","SOCIAL","MAGIC");
    private EngineAttributeQuestRules() { }
    public static boolean supports(Map<String,Object> c){return CODE.equals(s(c,"quest_code"));}
    public static BusinessException invalid(String reason){return new BusinessException(ErrorCode.QUEST_EVENT_CONFIG_MISSING,CODE+"："+reason);}
    public static void verify(Map<String,Object> c){
        var expected=Map.<String,Object>ofEntries(Map.entry("quest_pool_type","PUBLIC"),Map.entry("trigger_type","SOCIAL_CHECK"),Map.entry("progress_mode","SUCCESS_COUNT"),Map.entry("target_count",3),Map.entry("required_cell_tag","CANTERLOT_TRAIN_STATION"),Map.entry("difficulty_level",7),Map.entry("required_social_cost",1),Map.entry("reward_prestige",2),Map.entry("reward_coins",3),Map.entry("reward_item_count",0),Map.entry("enabled",1),Map.entry("require_full_social",0));
        for(var e:expected.entrySet())if(!same(c.get(e.getKey()),e.getValue()))throw invalid("核定字段错误："+e.getKey());
        for(String key:List.of("required_success_attributes","check_attribute_types")) {
            String text=s(c,key);if(text==null || !Arrays.asList(text.split(",",-1)).equals(ATTRIBUTES))throw invalid("属性集合、顺序或重复项错误："+key);
        }
        for(String key:List.of("required_cell_id","required_item_id","required_item_category","required_attribute_type","required_partner_mode","required_quest_point_code","reward_special_effect_id","on_accept_special_effect_id"))if(c.get(key)!=null)throw invalid("未核定依赖："+key);
        for(String key:List.of("required_coin_cost","required_prestige_cost","required_min_turns_after_accept","required_max_turns_after_accept","reward_coin_per_margin","reward_prestige_per_margin"))if(c.get(key)!=null && !same(c.get(key),0))throw invalid("未核定费用或奖励："+key);
    }
    public static List<Map<String,Object>> definitions(Map<String,Object> config){
        verify(config);var result=new ArrayList<Map<String,Object>>();int no=0;
        for(String attribute:Arrays.asList(s(config,"required_success_attributes").split(","))) {
            var g=new LinkedHashMap<String,Object>();g.put("objective_no",++no);g.put("quest_id",n(config,"id"));g.put("objective_key",CODE+":ATTRIBUTE:"+attribute);
            g.put("event_type","CHECK_RESOLVED");g.put("object_type","CHECK");g.put("source","V2_QUEST");g.put("action_type","QUEST_SOCIAL_CHECK");g.put("required_result_type","SUCCESS");
            g.put("required_cell_tag","CANTERLOT_TRAIN_STATION");g.put("progress_mode","DISTINCT_TARGET");g.put("target_count",1);g.put("attribute_type",attribute);g.put("difficulty",7);g.put("social_cost",1);g.put("settlement_phase","IMMEDIATE");g.put("unit","次");
            g.put("location_text","当前位于中心城火车站");g.put("text","在中心城火车站成功完成一次难度7的"+Map.of("SPEED","速度","SOCIAL","社交","MAGIC","魔法").get(attribute)+"判定");
            result.add(g);
        }
        return result;
    }
    public static void verifyGoal(Map<String,Object> config,Map<String,Object> goal){
        var expected=definitions(config).stream().filter(g->Objects.equals(g.get("objective_key"),goal.get("objective_key"))).findFirst().orElseThrow(()->invalid("未知或重复属性目标"));
        for(var e:expected.entrySet())if(!same(goal.get(e.getKey()),e.getValue()))throw invalid("目标字段错误："+e.getKey());
    }
    private static boolean same(Object actual,Object expected){
        if(!(expected instanceof Number))return Objects.equals(actual,expected);
        if(!(actual instanceof Number))return false;
        try{return new java.math.BigDecimal(actual.toString()).compareTo(new java.math.BigDecimal(expected.toString()))==0;}
        catch(NumberFormatException invalid){return false;}
    }
}
