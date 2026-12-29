package com.ariaplume.es.game.engine.review.team;

import com.ariaplume.es.game.engine.EngineAdmission;
import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 未审核：只转授已实现、可更换发动者的普通技能。自身替换、再复制、羁绊、入队事件不可传递。
public final class TeamBorrowing {
    private TeamBorrowing(){}
    private static final Set<String> SHARED=Set.of(
            "BIG_MAC_QUEST_COMPLETE_COINS_PLUS_2","LYRA_PARTNER_OFFER_CARD_PLUS_1",
            "CHEESE_RECRUIT_PRESTIGE_COST_MINUS_1","SCOOTALOO_UNUSED_RESOURCE_NEXT_TURN_BONUS",EngineAdmission.SWEETIE_REROLL,
            "FLASH_SENTRY_UNTARGETABLE_BY_STEAL","DIAMOND_MIND_0_STEAL_QUEST","SUNSET_STEAL_SUCCESS_PRESTIGE_PLUS_1",
            "TWILIGHT_ACTIVE_QUEST_LIMIT_3","TWILIGHT_QUEST_COMPLETE_PRESTIGE_PLUS_1","GRANNY_QUEST_EXCHANGE_SOCIAL_COST_MINUS_1",
            "APPLEJACK_RECRUIT_PRESTIGE_COINS_SUBSTITUTE","MAYOR_DISMISS_FREE_PRESTIGE_PLUS_1",
            "RAINBOW_SONIC_RAINBOOM_GAP_JUMP","RARITY_FASHION_DESIGN_DRAW_FASHION",
            "DJ_BUILDING_CHARM_CHECK_GAIN_COINS","OCTAVIA_BUILDING_MIND_CHECK_GAIN_PRESTIGE",
            "SPIKE_ACCEPT_QUEST_ANYWHERE_FULL_SOCIAL","DERPY_NOT_CONSIDERED_PARTNER_MARKET_SELL_IF_SOLO",
            "TRIXIE_STEAL_FAIL_SPEED_CHECK_CANCEL_PENALTY","PINKIE_PARTNER_SLOT_PLUS_3");
    // 长期选择绑定小苹花实例；临时借技不能向借用回合以外写预约或身份。
    private static final Set<String> PERMANENT=Set.of(TeamDecisions.REWRITE,"COCO_NEXT_CHECK_CHARM_OR_MIND",
            "STARLIGHT_PARTNER_SLOT_PLUS_1");
    public static boolean allowed(Map<String,Object> rule,boolean temporary){
        String effect=s(rule,"effect_id");
        return "NORMAL".equals(s(rule,"skill_type")) && !Boolean.FALSE.equals(rule.get("runtime_enabled"))
                && !Boolean.FALSE.equals(rule.get("admitted")) && effect!=null
                && (SHARED.contains(effect) || !temporary && PERMANENT.contains(effect));
    }
    public static Map<String,Object> project(Map<String,Object> rule,long sourceInstance,boolean temporary){
        if(!allowed(rule,temporary))throw new IllegalArgumentException("不可转授该伙伴技能");
        var projected=new LinkedHashMap<>(rule);
        projected.put("borrowedFromPlayerPartnerId",sourceInstance);
        projected.put("bossBorrowed",temporary);
        return projected;
    }
    // 展示只核验既有选择，不能借此获得执行资格。冻结奖励兑现时，来源可能已经离队。
    public static Optional<Map<String,Object>> presentationRule(EngineStore store,long game,long actor,String code,String effectId,long instance){
        if(!"APPLE_BLOOM".equals(code) || instance<=0)return Optional.empty();
        var choice=TeamDecisions.load(store,game,actor).get(TeamDecisions.COPY);
        if(choice==null || n(choice,"playerPartnerId")!=instance || !Objects.equals(effectId,s(choice,"borrowedEffectId")))return Optional.empty();
        return store.configs(game,ResourceKind.PARTNER_SKILL,true).stream()
                .filter(rule->n(rule,"partner_id")==n(choice,"sourcePartnerId") && allowed(rule,false) && effectId.equals(s(rule,"effect_id")))
                .findFirst();
    }
}
