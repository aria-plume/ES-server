package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import java.math.BigDecimal;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 只核定014；完整停留是明确例外，不能推广到其他停留或累计任务。
public final class EngineStayQuestRules {
    public static final String CODE="OFFICIAL_QUEST_014";
    private EngineStayQuestRules() { }
    public static boolean supports(Map<String,Object> config){return CODE.equals(s(config,"quest_code"));}
    public static BusinessException invalid(String reason){return new BusinessException(ErrorCode.QUEST_EVENT_CONFIG_MISSING,CODE+"："+reason);}
    public static void verify(Map<String,Object> config){
        var expected=Map.<String,Object>ofEntries(Map.entry("quest_pool_type","PUBLIC"),Map.entry("trigger_type","STAY_END_TURN"),Map.entry("progress_mode","SUCCESS_COUNT"),Map.entry("target_count",2),Map.entry("required_cell_tag","CITY_HALL"),Map.entry("reward_prestige",2),Map.entry("reward_coins",0),Map.entry("reward_item_count",0),Map.entry("required_social_cost",0),Map.entry("required_coin_cost",0),Map.entry("required_prestige_cost",0),Map.entry("require_full_social",0),Map.entry("enabled",1));
        for(var e:expected.entrySet())if(!same(config.get(e.getKey()),e.getValue()))throw invalid("核定配置错误："+e.getKey());
        for(String field:List.of("required_cell_id","required_quest_point_code","required_item_id","required_item_category","required_success_attributes","required_attribute_type","required_partner_mode","required_player_relation","reward_special_effect_id","on_accept_special_effect_id","check_attribute_types"))if(config.get(field)!=null)throw invalid("未核定依赖："+field);
        for(String field:List.of("required_max_turns_after_accept","reward_coin_per_margin","reward_prestige_per_margin","reward_failure_coins","reward_failure_prestige","reward_failure_item_count","failure_skip_turns"))if(config.get(field)!=null && !same(config.get(field),0))throw invalid("未核定计时或奖励："+field);
        if(config.get("required_min_turns_after_accept")!=null && !same(config.get("required_min_turns_after_accept"),0) && !same(config.get("required_min_turns_after_accept"),1))throw invalid("接取回合排除与旧字段冲突");
    }
    public static long target(List<Map<String,Object>> cells){
        var targets=cells.stream().filter(c->tag(c,"CITY_HALL")).toList();
        if(targets.size()!=1)throw new BusinessException(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,"014需要唯一市政厅；缺失或多个目标时须先核定规则，不能擅选");
        return n(targets.get(0),"id");
    }
    public static Map<String,Object> goal(Map<String,Object> config,long cell){
        verify(config);if(cell<=0)throw invalid("目标市政厅身份缺失");
        var g=new LinkedHashMap<String,Object>();g.put("objective_no",1);g.put("quest_id",n(config,"id"));g.put("objective_key",CODE+":MAIN");
        g.put("event_type","TURN_COMPLETED");g.put("entry_event_type","TURN_ENTERED");g.put("movement_event_type","ARRIVE_CELL");g.put("source","TURN_LIFECYCLE");
        g.put("progress_mode","COMPLETE_PERSONAL_TURNS");g.put("target_count",2);g.put("unit","完整个人回合");g.put("required_cell_tag","CITY_HALL");g.put("target_cell_id",cell);
        g.put("anchor","EXACT_CELL");g.put("exclude_accepting_turn",true);g.put("reset_on_departure",true);g.put("count_timing","AFTER_END_EFFECTS_AND_PENDING");g.put("settlement_phase","IMMEDIATE");
        g.put("text","在市政厅完整停留两个个人回合（接取回合不计，实际离开清零）");g.put("location_text","当前位于接取后核定的市政厅格");return g;
    }
    public static void verifyGoal(Map<String,Object> config,Map<String,Object> g,long cell){for(var e:goal(config,cell).entrySet())if(!same(g.get(e.getKey()),e.getValue()))throw invalid("目标规则缺失或损坏："+e.getKey());}
    private static boolean same(Object actual,Object expected){if(!(expected instanceof Number))return Objects.equals(actual,expected);if(!(actual instanceof Number))return false;try{return new BigDecimal(actual.toString()).compareTo(new BigDecimal(expected.toString()))==0;}catch(NumberFormatException bad){return false;}}
}
