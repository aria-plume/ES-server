package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.game.engine.EngineStore;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 复用本局副本、次数和临时效果；历史编码保持稳定，不从旧编码里的数值推导规则。
public final class EngineCharacterRules {
    private EngineCharacterRules(){}
    public static final String CHANCE="CHARACTER_CHANCE_DICE_CHECK_RESULT_PLUS_3",BRIAN="CHARACTER_BIG_BRIAN_SHAPESHIFT_ATTR_PLUS_1",ORANGE="CHARACTER_ORANGE_FEATHER_ACCEPT_QUEST_ANYWHERE",XUN="CHARACTER_XUN_YU_WEATHER_FACTORY_COINS",EGG="CHARACTER_EGG_WHITE_FREE_RAILWAY_2",TURBID="CHARACTER_TURBID_STAR_CHANGE_ITEM_CATEGORY";





    public static Map<String,Object> freeze(Map<String,Object> source){
        String code=s(source,"code");String expected=switch(code){case "INITIAL_CHANCE_DICE"->CHANCE;case "INITIAL_BIG_BRIAN"->BRIAN;case "INITIAL_ORANGE_FEATHER"->ORANGE;case "INITIAL_XUN_YU"->XUN;case "INITIAL_EGG_WHITE"->EGG;case "INITIAL_TURBID_STAR"->TURBID;default->null;};
        if(expected==null)return source;
        if(!expected.equals(s(source,"skill_effect_id")) || !"INITIAL".equals(s(source,"character_type")))throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.GAME_RULE_DEPENDENCY_MISSING,"初始角色技能身份与核定规则不符："+code);
        var result=new LinkedHashMap<>(source);result.put("sourceSkillText",source.get("skill_text"));
        Map<String,Object> rules=switch(code){
            case "INITIAL_CHANCE_DICE"->Map.of("maxUses",2,"finalValueBonus",4,"timing","ROLLED_BEFORE_CONFIRM","forestDirectionCap",6,"clearOnReroll",true);
            case "INITIAL_BIG_BRIAN"->Map.of("timing","START_AFTER_REFRESH","attributeLayer","CHARACTER_BEFORE_PARTNER_MAX","amount",1,"expiresAt","OWN_END","forcedOrganization",true);
            case "INITIAL_ORANGE_FEATHER"->Map.of("maxUses",1,"socialCost",1,"bypassLocationOnly",true);
            case "INITIAL_XUN_YU"->Map.of("maxUses",1,"arrivalTag","WEATHER_FACTORY","coins",4);
            case "INITIAL_EGG_WHITE"->Map.of("maxUses",2,"railwayCoins",0,"railwaySpeed",1);
            default->Map.of("maxUses",1,"scope","PLAYER_ITEM_INSTANCE","expiresAt","OWN_END");
        };result.put("characterSkillRulesVersion",1);result.put("rules",rules);
        if(CHANCE.equals(expected))result.put("skill_text","本局两次，已出点待确认时本次最终数值+4；重投清除本轮加成");
        if(EGG.equals(expected)){result.put("name","蛋黄");result.put("skill_text","前两次成功使用铁路免金币，每相邻站仍消耗1行动值");}return result;
    }
}
