package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 本批只定义核定配置和目标，不建立新的任务结算入口。
public final class EngineOrdinaryQuestRules {
    private EngineOrdinaryQuestRules() { }
    public static boolean supports(Map<String,Object> config) {
        return Set.of("OFFICIAL_QUEST_038","OFFICIAL_QUEST_042").contains(Objects.toString(config.get("quest_code"),""));
    }
    public static void verify(Map<String,Object> config) {
        boolean check="OFFICIAL_QUEST_038".equals(s(config,"quest_code"));
        var expected=new LinkedHashMap<String,Object>();
        expected.put("quest_pool_type","PUBLIC");expected.put("progress_mode","SUCCESS_COUNT");
        expected.put("trigger_type",check?"SOCIAL_CHECK":"SUBMIT_ITEM");expected.put("target_count",check?3:1);
        expected.put("required_cell_tag",check?"SUGARCUBE_CORNER":"TWILIGHT_CASTLE");
        expected.put("required_social_cost",check?1:0);expected.put("required_coin_cost",0);expected.put("required_prestige_cost",0);
        expected.put("reward_prestige",check?1:2);expected.put("reward_coins",3);expected.put("reward_item_count",0);
        expected.put("require_full_social",0);expected.put("enabled",1);expected.put("implementation_status","IMPLEMENTED");
        if(check){expected.put("difficulty_level",7);expected.put("check_attribute_types","STRENGTH,SPEED,SOCIAL,CHARM,MAGIC,MIND");}
        expected.put("required_item_category",check?null:"法器");expected.put("required_item_id",null);
        for(String field:List.of("required_success_attributes","required_attribute_type","required_partner_mode","required_quest_point_code","required_cell_id"))expected.put(field,null);
        for(String field:List.of("reward_coin_per_margin","reward_prestige_per_margin","required_min_turns_after_accept","required_max_turns_after_accept"))expected.put(field,0);
        for(var e:expected.entrySet())if(!same(config.get(e.getKey()),e.getValue()))throw invalid(config,"核定任务字段错误："+e.getKey());
    }
    public static Map<String,Object> goal(Map<String,Object> config) {
        verify(config);boolean check="OFFICIAL_QUEST_038".equals(s(config,"quest_code"));
        var goal=new LinkedHashMap<String,Object>();
        goal.put("objective_no",1);goal.put("quest_id",n(config,"id"));goal.put("objective_key",s(config,"quest_code")+":MAIN");
        goal.put("event_type",check?"CHECK_RESOLVED":"QUEST_ITEM_SUBMITTED");goal.put("object_type",check?"CHECK":"ITEM");
        goal.put("source",check?"V2_QUEST":"QUEST_SUBMIT");goal.put("action_type",check?"QUEST_SOCIAL_CHECK":"SUBMIT_QUEST_ITEM");
        goal.put("required_result_type","SUCCESS");goal.put("required_cell_tag",s(config,"required_cell_tag"));
        goal.put("progress_mode","SUCCESS_COUNT");goal.put("target_count",check?3:1);goal.put("unit",check?"次":"件");
        goal.put("settlement_phase","IMMEDIATE");
        goal.put("text",check?"在方糖屋成功完成3次难度7的任意属性判定（可重复属性）":"在暮光城堡提交1件法器（消耗道具，不发动使用效果）");
        goal.put("location_text",check?"当前位于方糖屋":"当前位于暮光城堡");
        goal.put("required_identity_fields",check?List.of("playerQuestId","checkId","checkLogId"):List.of("playerQuestId","playerItemId","gameItemCardId"));
        if(check){goal.put("difficulty",7);goal.put("social_cost",1);goal.put("check_attribute_types",List.of("STRENGTH","SPEED","SOCIAL","CHARM","MAGIC","MIND"));}
        else goal.put("item_category","法器");
        return goal;
    }
    public static void verifyGoal(Map<String,Object> config,Map<String,Object> goal) {
        for(var e:goal(config).entrySet())if(!same(goal.get(e.getKey()),e.getValue()))throw invalid(config,"目标副本字段错误："+e.getKey());
    }
    private static boolean same(Object actual,Object expected) {
        return expected instanceof Number n?actual instanceof Number a && a.longValue()==n.longValue():Objects.equals(actual,expected);
    }
    private static BusinessException invalid(Map<String,Object> config,String reason) {
        return new BusinessException(ErrorCode.QUEST_EVENT_CONFIG_MISSING,s(config,"quest_code")+"："+reason);
    }
}
