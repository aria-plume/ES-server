package com.ariaplume.es.game.engine.review.partnerquests;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 仅核验本地未审核清单，不通过模板 IMPLEMENTED 标志批量放行。
final class PartnerQuestRules {
    private PartnerQuestRules() {}
    static final String MARKET="OFFICIAL_QUEST_009", BALL="OFFICIAL_QUEST_011", RODEO="OFFICIAL_QUEST_044",
            PAY="OFFICIAL_QUEST_048", CASTLE="OFFICIAL_QUEST_059", HELL="OFFICIAL_QUEST_061",
            ALICORN="OFFICIAL_QUEST_067", MAGIC="OFFICIAL_QUEST_068", SOLO="OFFICIAL_QUEST_071", SIX="OFFICIAL_QUEST_073";
    static final Set<String> CONTESTS=Set.of(BALL,RODEO);
    static final Set<String> TREASURES=Set.of(ALICORN,MAGIC,SOLO,SIX);
    static final Set<String> STATE=Set.of(ALICORN,MAGIC,SIX);
    static final Set<String> ALICORNS=Set.of("TWILIGHT_SPARKLE","PRINCESS_CELESTIA","PRINCESS_LUNA","PRINCESS_CADANCE","FLURRY_HEART");
    static final Set<String> ATTRIBUTES=Set.of("STRENGTH","SPEED","SOCIAL","MAGIC","CHARM","MIND");
    private static final String CHOICE="CHOICE_PARTNER_OFFER_1_OR_PRESTIGE_4", WIN="QUEST_REWARD_IMMEDIATE_WIN";
    record Rule(String trigger,String tag,String event,String onAccept,String reward,String relation) {}
    static final Map<String,Rule> RULES=Map.of(
            MARKET,new Rule("QUEST_EXCHANGE","RAINBOW_FALLS_MARKET","QUEST_EXCHANGED",null,null,null),
            BALL,new Rule("FULL_SOCIAL_CHECK","APPLELOOSA","QUEST_CONTEST_FINISHED",null,CHOICE,null),
            RODEO,new Rule("FULL_SOCIAL_CHECK","BALTIMARE","QUEST_CONTEST_FINISHED",null,CHOICE,null),
            PAY,new Rule("PAY_RESOURCE","LAS_PEGASUS","QUEST_RESOURCE_PAID",null,CHOICE,null),
            CASTLE,new Rule("ARRIVE_QUEST_POINT_WITH_PARTNER","OLD_CASTLE","QUEST_CASTLE_REACHED",null,"CELL_INVESTIGATION_DIFFICULTY_MINUS_3",null),
            HELL,new Rule("RELEASE_BOSS","HELL","QUEST_RELEASE_REACHED",null,null,"LOWEST_EQUIVALENT_PRESTIGE_WITH_ANY_OVER_10"),
            ALICORN,new Rule("TREASURE_STATE_CHECK",null,"QUEST_PARTNER_STATE_MET","QUEST_ALICORN_RECRUIT_PRESTIGE_COST_MINUS_3",WIN,"ACTIVE_ALICORN_PARTNERS_AT_LEAST_3"),
            MAGIC,new Rule("TREASURE_STATE_CHECK",null,"QUEST_PARTNER_STATE_MET","QUEST_UNFINISHED_MAGIC_PARTNER_MAGIC_PLUS_2",null,"ACTIVE_MAGIC_PANEL_SUM_WITH_PLUS_2_AT_LEAST_18"),
            SOLO,new Rule("QUEST_COMPLETED",null,"QUEST_SOLO_COMPLETION",null,null,null),
            SIX,new Rule("TREASURE_STATE_CHECK",null,"QUEST_PARTNER_STATE_MET",null,WIN,"OWNED_PARTNERS_AT_LEAST_6_AND_EQUIV_GT_20"));

    static void validate(Map<String,Object> config) {
        String code=s(config,"quest_code");
        Rule rule=RULES.get(code);
        if(rule==null || !rule.trigger.equals(s(config,"trigger_type"))
                || !Objects.equals(rule.tag,s(config,"required_cell_tag"))
                || !Objects.equals(rule.onAccept,s(config,"on_accept_special_effect_id"))
                || !Objects.equals(rule.reward,s(config,"reward_special_effect_id"))
                || !Objects.equals(rule.relation,s(config,"required_player_relation"))
                || !(TREASURES.contains(code)?"TREASURE":"PUBLIC").equals(s(config,"quest_pool_type"))
                || n(config,"required_coin_cost")!=(PAY.equals(code)?5:0)
                || n(config,"reward_coins")!=(BALL.equals(code)?3:0)
                || n(config,"reward_prestige")!=(MAGIC.equals(code)?15:0)
                || n(config,"reward_failure_coins")!=(RODEO.equals(code)?3:0)
                || n(config,"reward_item_count")!=0 || n(config,"required_cell_id")!=0
                || n(config,"required_prestige_cost")!=0 || n(config,"required_social_cost")!=0
                || n(config,"target_count")!=switch(code){case BALL->12;case RODEO->3;case SOLO->2;default->1;})
            throw invalid(code);
        if(CONTESTS.contains(code)) {
            String mode=BALL.equals(code)?"CHECK_DICE_SUM":"CHECK_ATTEMPT_SUCCESS_THRESHOLD";
            if(!mode.equals(s(config,"progress_mode")) || n(config,"require_full_social")!=1
                    || n(config,"difficulty_level")!=(RODEO.equals(code)?6:0)
                    || RODEO.equals(code) && !"NONE".equals(s(config,"required_partner_mode")))throw invalid(code);
            for(String key:List.of("check_attribute_types","required_success_attributes")) {
                var values=Arrays.asList(Objects.toString(config.get(key),"").split(","));
                if(values.size()!=6 || !ATTRIBUTES.equals(new HashSet<>(values)))throw invalid(code);
            }
        } else if(!"SUCCESS_COUNT".equals(s(config,"progress_mode")))throw invalid(code);
        if(CASTLE.equals(code) && !"ANY".equals(s(config,"required_partner_mode")))throw invalid(code);
    }

    private static BusinessException invalid(String code) {
        return new BusinessException(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,"未审核伙伴任务副本与已接规则不一致："+code);
    }
    static boolean inProgress(Map<String,Object> q) { return q!=null && "IN_PROGRESS".equals(s(q,"status")); }
    static BusinessException unavailable(String text) { return new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,text); }
    static long id(Map<String,Object> payload,String key) {
        Object raw=payload.get(key);
        if((raw instanceof Integer || raw instanceof Long) && ((Number)raw).longValue()>0)return ((Number)raw).longValue();
        throw new BusinessException(ErrorCode.PARAM_INVALID,"缺少有效实例标识："+key);
    }
}
