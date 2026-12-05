package com.ariaplume.es.game.engine;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class EngineAdmission {
    public static final String ENGINE = "EVENT_V2";
    public static final String CORE_1 = "CORE_1";
    public static final String CORE_2 = "CORE_2_QUEST_052";
    public static final String CORE_3 = "CORE_3_ITEM_1017";
    public static final String CORE_4 = "CORE_4_ACTIVE_DICE_SWEETIE";
    public static final String CORE_5 = "CORE_5_QUESTS_038_042";
    public static final String CORE_6 = "CORE_6_QUEST_049";
    public static final String CORE_7 = "CORE_7_QUEST_014";
    public static final String CORE_8 = "CORE_8_DECK_LIFECYCLE";
    public static final String CORE_9 = "CORE_9_PUBLIC_SHOP";
    public static final String BATCH = CORE_9;
    public static final String DISMISS_PARTNER = "DISMISS_PARTNER";
    public static final Set<String> SUPPORTED_BATCHES = Set.of(CORE_1, CORE_2, CORE_3, CORE_4, CORE_5, CORE_6, CORE_7, CORE_8, CORE_9);
    public static final Set<String> CHARACTERS = Set.of("INITIAL_HONG_FANG", "INITIAL_EQUATIONS", "INITIAL_YE_LING", "INITIAL_DAN_QING");
    public static final Set<String> PRE_SWEETIE_PARTNERS = Set.of("PRINCESS_LUNA", "BIG_MAC");
    public static final Set<String> PARTNERS = Set.of("PRINCESS_LUNA", "BIG_MAC", "SWEETIE_BELLE");
    public static final Set<String> PUBLIC_SHOP_PARTNERS = Set.of("PRINCESS_LUNA", "BIG_MAC", "SWEETIE_BELLE","LYRA","CHEESE_SANDWICH","SCOOTALOO");
    public static final Set<Long> PRE_POTION_ITEMS = Set.of(1003L, 1005L, 1013L, 1018L);
    public static final Set<Long> ITEMS = Set.of(1003L, 1005L, 1013L, 1017L, 1018L);
    public static final Set<String> CORE_1_QUESTS = Set.of("OFFICIAL_QUEST_006", "OFFICIAL_QUEST_007", "OFFICIAL_QUEST_010",
            "OFFICIAL_QUEST_013", "OFFICIAL_QUEST_015", "OFFICIAL_QUEST_016", "OFFICIAL_QUEST_017",
            "OFFICIAL_QUEST_018", "OFFICIAL_QUEST_021", "OFFICIAL_QUEST_022", "OFFICIAL_QUEST_023",
            "OFFICIAL_QUEST_025", "OFFICIAL_QUEST_026", "OFFICIAL_QUEST_045", "OFFICIAL_QUEST_046",
            "OFFICIAL_QUEST_047", "OFFICIAL_QUEST_050", "OFFICIAL_QUEST_051", "OFFICIAL_QUEST_066");
    public static final Set<String> QUESTS;
    public static final Set<String> CORE_2_QUESTS;
    public static final Set<String> CORE_5_QUESTS;
    public static final Set<String> CORE_6_QUESTS;
    static {
        var quests = new HashSet<>(CORE_1_QUESTS);
        quests.add("OFFICIAL_QUEST_052");
        CORE_2_QUESTS = Set.copyOf(quests);
        quests.addAll(Set.of("OFFICIAL_QUEST_038","OFFICIAL_QUEST_042"));
        CORE_5_QUESTS = Set.copyOf(quests);
        quests.add("OFFICIAL_QUEST_049");
        CORE_6_QUESTS = Set.copyOf(quests);
        quests.add("OFFICIAL_QUEST_014");
        QUESTS = Set.copyOf(quests);
    }
    public static final Set<String> ACTIONS = Set.of("MOVE_ONE_STEP", "USE_RAILWAY", "WORK", "ACCEPT_QUEST", "ABANDON_QUEST", "SUBMIT_QUEST",
            "SUBMIT_QUEST_ITEM", "PAY_QUEST_RESOURCE", "REFRESH_QUEST_OFFERS", "QUEST_SOCIAL_CHECK", "QUEST_FULL_SOCIAL_CHECK",
            "DRAW_PARTNER_OFFER", "RECRUIT_PARTNER_FROM_OFFER", "RECRUIT_PARTNER", "SHOP_BUY_ITEM", "SHOP_SELL_ITEM", "SHOP_REFRESH",
            "PLAY_ITEM", "EQUIP_ITEM", "USE_ITEM", "UNEQUIP_ITEM", "DISCARD_ITEM", "USE_CHARACTER_SKILL",
            "RESOLVE_TURN_START_EFFECT", "END_TURN", DISMISS_PARTNER);
    public static final String SWEETIE_REROLL = "SWEETIE_BELLE_ACTIVE_REROLL_CHAIN";
    public static final Set<String> PRE_SWEETIE_EFFECTS = Set.of("PARTNER_NO_EFFECT", "BIG_MAC_QUEST_COMPLETE_COINS_PLUS_2",
            "APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1", "BOND_LUNA_CELESTIA_MATCH_HIGHEST_PRESTIGE",
            "CHARACTER_HONG_FANG_SET_DICE_6", "CHARACTER_EQUATIONS_START_DRAW_ITEM_3_CHOOSE_1",
            "CHARACTER_YE_LING_EXTRA_TURN_PENDING", "CHARACTER_DAN_QING_WIN_TARGET_22_PRESTIGE");
    public static final Set<String> EFFECTS;
    static { var effects=new HashSet<>(PRE_SWEETIE_EFFECTS);effects.add(SWEETIE_REROLL);EFFECTS=Set.copyOf(effects); }

    public void action(String action) {
        if (!ACTIONS.contains(action)) throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED, "尚未开放行动：" + action);
    }
    public void action(String action,Map<String,Object> state) {
        var actions=EngineStore.object(state.get("admission_json")).get("actions");
        if(!(actions instanceof Collection<?> values))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"缺少本局行动准入清单");
        if(DISMISS_PARTNER.equals(action) ? !partnerRecruitment(state) : !values.contains(action) && !"SUBMIT_QUEST".equals(action))
            throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"该对局未开放行动："+action);
        // 副本不能要求当前程序没有实现的处理器；未来批次须显式保留旧批次兼容。
        action(action);
    }

    public boolean admitted(ResourceKind kind, Map<String,Object> row) {
        return admitted(kind,row,BATCH);
    }
    public boolean admitted(ResourceKind kind, Map<String,Object> row,String batch) {
        if (row.get("enabled") instanceof Number n && n.intValue() != 1) return false;
        return switch (kind) {
            case CHARACTER -> CHARACTERS.contains(row.get("code"));
            case PARTNER -> partnersForBatch(batch).contains(row.get("partner_code"));
            case ITEM -> ITEMS.contains(((Number) row.get("id")).longValue());
            case QUEST -> QUESTS.contains(row.get("quest_code"));
            case TREASURE, BOSS, INVESTIGATION -> false;
            // 地图不属于卡牌准入；道路通行由旧地图规则和实际玩家状态决定。
            case CELL, EDGE -> true;
            default -> true;
        };
    }

    public void effect(String id) {
        if (id != null && !id.isBlank() && !EFFECTS.contains(id))
            throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED, "尚未开放效果：" + id);
    }
    public static Map<String,Object> manifest() {
        return manifest(BATCH);
    }
    public static Map<String,Object> manifest(String batch) {
        if (!SUPPORTED_BATCHES.contains(batch)) throw new BusinessException(ErrorCode.GAME_ENGINE_INCOMPATIBLE,"未知运行批次："+batch);
        var manifest=new TreeMap<String,Object>(Map.of("engineVersion",ENGINE,"batchId",batch,"characters",new TreeSet<>(CHARACTERS),"partners",new TreeSet<>(partnersForBatch(batch)),
                "items",new TreeSet<>(itemsForBatch(batch)),"quests",new TreeSet<>(questsForBatch(batch)),"actions",new TreeSet<>(ACTIONS),"effects",new TreeSet<>(usesActiveDice(batch)?EFFECTS:PRE_SWEETIE_EFFECTS),
                "closedScopes",List.of("INVESTIGATION","BOSS","STEAL","LEGACY_RUNTIME")));
        if(!CORE_9.equals(batch)) {
            var actions=new TreeSet<>(ACTIONS);actions.remove(DISMISS_PARTNER);manifest.put("actions",actions);
        }
        if(usesActiveDice(batch))manifest.put("activeDice",Map.of("version",1,"businessTypes",List.of("QUEST","WORK","PARTNER_RECRUIT"),"rerollTimeoutSeconds",120,"sweetiePersonalTurnChain",true));
        if(CORE_7.equals(batch) || CORE_8.equals(batch) || CORE_9.equals(batch) || BATCH.equals(batch))manifest.put("completeStay",Map.of("version",1,"entryEvent","TURN_ENTERED","endEvent","TURN_COMPLETED","resetOnDeparture",true));
        if(CORE_8.equals(batch) || CORE_9.equals(batch) || BATCH.equals(batch))manifest.put("deckLifecycle",deckCapability());
        if(CORE_9.equals(batch) || BATCH.equals(batch))manifest.put("publicShop",publicShopCapability());
        return manifest;
    }
    public static Set<Long> itemsForBatch(String batch) {
        if(!SUPPORTED_BATCHES.contains(batch))throw new BusinessException(ErrorCode.GAME_ENGINE_INCOMPATIBLE);
        return CORE_3.equals(batch) || usesActiveDice(batch)?ITEMS:PRE_POTION_ITEMS;
    }
    public static Set<String> partnersForBatch(String batch) { return CORE_9.equals(batch)?PUBLIC_SHOP_PARTNERS:usesActiveDice(batch)?PARTNERS:PRE_SWEETIE_PARTNERS; }
    public static Set<String> questsForBatch(String batch) {
        if(!SUPPORTED_BATCHES.contains(batch))throw new BusinessException(ErrorCode.GAME_ENGINE_INCOMPATIBLE);
        return CORE_1.equals(batch)?CORE_1_QUESTS:(CORE_7.equals(batch)||CORE_8.equals(batch)||CORE_9.equals(batch)||BATCH.equals(batch))?QUESTS:CORE_6.equals(batch)?CORE_6_QUESTS:CORE_5.equals(batch)?CORE_5_QUESTS:CORE_2_QUESTS;
    }
    public static boolean usesActiveDice(String batch) { return CORE_4.equals(batch) || CORE_5.equals(batch) || CORE_6.equals(batch) || CORE_7.equals(batch) || CORE_8.equals(batch) || CORE_9.equals(batch) || BATCH.equals(batch); }
    public static boolean completeStay(Map<String,Object> state){
        if(!Set.of(CORE_7,CORE_8,CORE_9).contains(EngineStore.s(state,"batch_id")))return false;
        if(!Objects.equals(EngineStore.object(state.get("admission_json")).get("completeStay"),Map.of("version",1,"entryEvent","TURN_ENTERED","endEvent","TURN_COMPLETED","resetOnDeparture",true)))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"缺少本局完整停留能力快照");
        return true;
    }
    public static boolean activeDice(Map<String,Object> state) {
        if(!usesActiveDice(EngineStore.s(state,"batch_id")))return false;
        var capability=EngineStore.object(state.get("admission_json")).get("activeDice");
        if(!(capability instanceof Map<?,?> m) || !Objects.equals(m.get("version"),1) || !Objects.equals(m.get("rerollTimeoutSeconds"),120)
                || !Boolean.TRUE.equals(m.get("sweetiePersonalTurnChain")) || !Objects.equals(m.get("businessTypes"),List.of("QUEST","WORK","PARTNER_RECRUIT")))
            throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"缺少本局完整主动投骰能力快照");
        return true;
    }
    private static Map<String,Object> deckCapability(){return Map.of("version",1,"kinds",List.of("QUEST","ITEM","TREASURE","PARTNER"),"recycleOnEmpty",true,"shuffleReturnedWithDeck",true,"repeatInstances",true);}
    public static boolean deckLifecycle(Map<String,Object> state){
        if(!Set.of(CORE_8,CORE_9).contains(EngineStore.s(state,"batch_id")))return false;
        if(!Objects.equals(EngineStore.object(state.get("admission_json")).get("deckLifecycle"),deckCapability()))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"缺少本局牌堆生命周期快照");
        return true;
    }
    private static Map<String,Object> publicShopCapability(){return Map.of("version",1,"scope","GAME","capacity",3,"initializeOnce",true);}
    public static boolean publicShop(Map<String,Object> state){
        if(!CORE_9.equals(EngineStore.s(state,"batch_id")))return false;
        if(!Objects.equals(EngineStore.object(state.get("admission_json")).get("publicShop"),publicShopCapability()))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"缺少本局公共商店能力快照");
        return true;
    }
    public static boolean partnerRecruitment(Map<String,Object> state){return CORE_9.equals(EngineStore.s(state,"batch_id"));}
    // 运行协议能力独立于伙伴、地图及任务提交版本；不回写已有局的准入快照。
    public static boolean serverDice(Map<String,Object> state){return CORE_9.equals(EngineStore.s(state,"batch_id")) && activeDice(state);}
}
