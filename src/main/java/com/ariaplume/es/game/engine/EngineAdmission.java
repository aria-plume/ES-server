package com.ariaplume.es.game.engine;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class EngineAdmission {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.ReviewRuntime review;
    public static final String ENGINE = "EVENT_V2";
    public static final String CORE_9 = "CORE_9_PUBLIC_SHOP";
    public static final String BATCH = CORE_9;
    public static final String DISMISS_PARTNER = "DISMISS_PARTNER";
    public static final Set<String> SUPPORTED_BATCHES = Set.of(CORE_9);
    public static final Set<String> CHARACTERS = Set.of("INITIAL_CHANCE_DICE","INITIAL_BIG_BRIAN","INITIAL_ORANGE_FEATHER","INITIAL_XUN_YU","INITIAL_HONG_FANG","INITIAL_EGG_WHITE","INITIAL_TURBID_STAR","INITIAL_EQUATIONS","INITIAL_YE_LING","INITIAL_DAN_QING");
    public static final Set<String> PARTNERS = com.ariaplume.es.game.engine.partner.PartnerAdmissionRules.DEFINITIONS.keySet();
    public static final Set<Long> ITEMS = Set.of(1001L,1002L,1003L,1004L,1005L,1006L,1007L,1008L,1009L,1010L,1011L,1012L,1013L,1014L,1015L,1016L,1017L,1018L,1019L,1020L,1021L,1022L,1023L,1024L,1025L,1027L,1028L,1029L,1030L,1031L,1032L,1033L,1034L,1035L,1036L,1037L,1038L,1039L);
    // 正式任务独立声明，不能通过已停用批次的累加集合决定准入。
    private static final Set<String> BASE_QUESTS = Set.of("OFFICIAL_QUEST_006", "OFFICIAL_QUEST_007", "OFFICIAL_QUEST_010",
            "OFFICIAL_QUEST_013", "OFFICIAL_QUEST_014", "OFFICIAL_QUEST_015", "OFFICIAL_QUEST_016", "OFFICIAL_QUEST_017",
            "OFFICIAL_QUEST_018", "OFFICIAL_QUEST_021", "OFFICIAL_QUEST_022", "OFFICIAL_QUEST_023",
            "OFFICIAL_QUEST_025", "OFFICIAL_QUEST_026", "OFFICIAL_QUEST_038", "OFFICIAL_QUEST_042", "OFFICIAL_QUEST_045", "OFFICIAL_QUEST_046",
            "OFFICIAL_QUEST_047", "OFFICIAL_QUEST_049", "OFFICIAL_QUEST_050", "OFFICIAL_QUEST_051", "OFFICIAL_QUEST_052", "OFFICIAL_QUEST_066");
    public static final Set<String> QUESTS=reviewQuests();
    private static Set<String> reviewQuests(){var quests=new TreeSet<>(BASE_QUESTS);quests.addAll(com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestReviewService.CODES);quests.addAll(com.ariaplume.es.game.engine.review.expansion.QuestPackRules.CODES);return Collections.unmodifiableSet(quests);}
    public static final Set<String> ACTIONS = Set.of("MOVE_ONE_STEP", "USE_RAILWAY", "WORK", "ACCEPT_QUEST", "ABANDON_QUEST", "SUBMIT_QUEST",
            "SUBMIT_QUEST_ITEM", "PAY_QUEST_RESOURCE", "REFRESH_QUEST_OFFERS", "QUEST_SOCIAL_CHECK", "QUEST_FULL_SOCIAL_CHECK",
            "DRAW_PARTNER_OFFER", "RECRUIT_PARTNER_FROM_OFFER", "RECRUIT_PARTNER", "SHOP_BUY_ITEM", "SHOP_SELL_ITEM", "SHOP_REFRESH",
            "PLAY_ITEM", "EQUIP_ITEM", "USE_ITEM", "UNEQUIP_ITEM", "DISCARD_ITEM", "USE_CHARACTER_SKILL", "USE_PARTNER_SKILL",
            "RESOLVE_TURN_START_EFFECT", "STAFF_GAP_MOVE", "RESOURCE_EXCHANGE", "STEAL", "END_TURN", DISMISS_PARTNER);
    public static final String SWEETIE_REROLL = "SWEETIE_BELLE_ACTIVE_REROLL_CHAIN";
    public static final Set<String> EFFECTS = Set.of("PARTNER_NO_EFFECT", "BIG_MAC_QUEST_COMPLETE_COINS_PLUS_2",
            "THUNDERCLOUD_PLACE_CHECK_DIFFICULTY_MARKER","TOKEN_HOLD_REJECTED_PARTNER",
            "TALISMAN_STEAL_CHECK_PLUS_2","BLACK_STONE_STEAL_DISABLE_TARGET","MASK_STEAL_FAIL_CANCEL_PENALTY","BOW_MIND_GTE_5_UNTARGETABLE",
            "MACHINE_NO_PARTNER_HAND_EQUIPMENT_ACTIVE","APPLE_PIE_RANGE_SKIP_NEXT_TURN","PAPER_PEN_SAME_CELL_STEAL_NORMAL_QUEST",
            "APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1", "TROPHY_SELL_GAIN_PRESTIGE_2", "HEADPHONES_DOUBLE_EQUIPMENT_POSITIVE_ATTR",
            "PET_NO_PARTNER_ALL_ATTR_PLUS_1_PARTNER_SLOT_MINUS_1", "STORYBOOK_AFTER_QUEST_MAGIC_REVEAL", "STAFF_MAGIC_AS_ACTION_AND_GAP_TELEPORT", "MIC_FREE_SHOP_REFRESH_2", "TRAILER_LOAD_PLUS_1_NO_PARTNER_SWAP", "GLASSES_CHARM_GTE_5_CHECK_DIFFICULTY_MINUS_1", "GEM_SELL_DRAW_ITEMS_2", "TELESCOPE_PRIVATE_BUY_REMOVED_SHOP_ITEM",
            "CHARACTER_HONG_FANG_SET_DICE_6", "CHARACTER_EQUATIONS_START_DRAW_ITEM_3_CHOOSE_1",
            "CHARACTER_YE_LING_EXTRA_TURN_PENDING", "CHARACTER_DAN_QING_WIN_TARGET_22_PRESTIGE", SWEETIE_REROLL,
            "CHARACTER_CHANCE_DICE_CHECK_RESULT_PLUS_3","CHARACTER_BIG_BRIAN_SHAPESHIFT_ATTR_PLUS_1","CHARACTER_ORANGE_FEATHER_ACCEPT_QUEST_ANYWHERE","CHARACTER_XUN_YU_WEATHER_FACTORY_COINS","CHARACTER_EGG_WHITE_FREE_RAILWAY_2","CHARACTER_TURBID_STAR_CHANGE_ITEM_CATEGORY");

    public void action(String action) {
        if (!ACTIONS.contains(action) && !review.handles(action)) throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED, "尚未开放行动：" + action);
    }
    public void action(String action,Map<String,Object> state) {
        requireBatch(EngineStore.s(state,"batch_id"));
        var actions=EngineStore.object(state.get("admission_json")).get("actions");
        if(!(actions instanceof Collection<?> values))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"缺少本局行动准入清单");
        if(DISMISS_PARTNER.equals(action) ? !partnerRecruitment(state) : !values.contains(action) && !Set.of("SUBMIT_QUEST","STEAL","USE_PARTNER_SKILL").contains(action))
            throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"该对局未开放行动："+action);
        // 副本不能要求当前程序没有实现的处理器。
        action(action);
    }

    public boolean admitted(ResourceKind kind, Map<String,Object> row) {
        return admitted(kind,row,BATCH);
    }
    public boolean admitted(ResourceKind kind, Map<String,Object> row,String batch) {
        requireBatch(batch);
        if (row.get("enabled") instanceof Number n && n.intValue() != 1) return false;
        return switch (kind) {
            case CHARACTER -> CHARACTERS.contains(row.get("code"));
            case PARTNER -> partnersForBatch(batch).contains(row.get("partner_code"));
            case ITEM -> ITEMS.contains(((Number) row.get("id")).longValue());
            case QUEST -> QUESTS.contains(row.get("quest_code"));
            case BOSS -> com.ariaplume.es.game.engine.review.boss.BossReviewService.CODES.contains(row.get("boss_code"));
            case TREASURE, INVESTIGATION -> com.ariaplume.es.game.engine.review.investigation.InvestigationReviewService.admit(kind,row);
            // 地图不属于卡牌准入；道路通行由旧地图规则和实际玩家状态决定。
            case CELL, EDGE -> true;
            default -> true;
        };
    }

    public void effect(String id) {
        if (id != null && !id.isBlank() && !EFFECTS.contains(id) && !Set.of("KEY_HELL_LOWEST_PRESTIGE_RECRUIT_VILLAIN","HARMONY_SOURCE_DEFEAT_VILLAIN_GAIN_PRESTIGE_10","BADGE_TURN_START_SPEND_ALL_ACTION_MOVE_ANYWHERE","TWILIGHT_SCEPTER_NO_PARTNER_CHECK_DIFFICULTY_MINUS_1","SOUND_SYSTEM_PARTNER_POINT_GAIN_DJ_OCTAVIA","WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE","JUICER_TURN_START_GAIN_COINS_2","RELIC_SELL_CHOOSE_PRESTIGE_5_OR_COINS_15").contains(id) && !com.ariaplume.es.game.engine.partner.PartnerAdmissionRules.runtimeEffect(id))
            throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED, "尚未开放效果：" + id);
    }
    public static Map<String,Object> manifest() {
        return manifest(BATCH);
    }
    public Map<String,Object> runtimeManifest(String batch){var m=new LinkedHashMap<>(manifest(batch));var actions=new TreeSet<>(ACTIONS);actions.addAll(review.actions());m.put("actions",actions);m.put("reviewModules",review.moduleKeys());m.put("reviewStatus","UNREVIEWED_LOCAL");return m;}
    public static Map<String,Object> manifest(String batch) {
        if (!SUPPORTED_BATCHES.contains(batch)) throw new BusinessException(ErrorCode.GAME_ENGINE_INCOMPATIBLE,"未知运行批次："+batch);
        var manifest=new TreeMap<String,Object>(Map.of("engineVersion",ENGINE,"batchId",batch,"characters",new TreeSet<>(CHARACTERS),"partners",new TreeSet<>(partnersForBatch(batch)),
                "items",new TreeSet<>(itemsForBatch(batch)),"quests",new TreeSet<>(questsForBatch(batch)),"actions",new TreeSet<>(ACTIONS),"effects",new TreeSet<>(EFFECTS),
                "closedScopes",List.of("LEGACY_RUNTIME")));
        manifest.put("activeDice",Map.of("version",1,"businessTypes",List.of("QUEST","WORK","PARTNER_RECRUIT"),"rerollTimeoutSeconds",120,"sweetiePersonalTurnChain",true));
        manifest.put("completeStay",Map.of("version",1,"entryEvent","TURN_ENTERED","endEvent","TURN_COMPLETED","resetOnDeparture",true));
        manifest.put("deckLifecycle",deckCapability());
        manifest.put("publicShop",publicShopCapability());
        manifest.put("characterSkills",Map.of("version",1,"roleCount",10));
        return manifest;
    }
    public static Set<Long> itemsForBatch(String batch) {
        requireBatch(batch);
        return ITEMS;
    }
    public static Set<String> partnersForBatch(String batch) { requireBatch(batch); return PARTNERS; }
    public static Set<String> questsForBatch(String batch) {
        requireBatch(batch);
        return QUESTS;
    }
    private static void requireBatch(String batch) {
        if (!CORE_9.equals(batch)) throw new BusinessException(ErrorCode.GAME_ENGINE_INCOMPATIBLE,"不支持的运行批次："+batch);
    }
    public static boolean usesActiveDice(String batch) { requireBatch(batch); return true; }
    public static boolean completeStay(Map<String,Object> state){
        requireBatch(EngineStore.s(state,"batch_id"));
        if(!Objects.equals(EngineStore.object(state.get("admission_json")).get("completeStay"),Map.of("version",1,"entryEvent","TURN_ENTERED","endEvent","TURN_COMPLETED","resetOnDeparture",true)))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"缺少本局完整停留能力快照");
        return true;
    }
    public static boolean activeDice(Map<String,Object> state) {
        requireBatch(EngineStore.s(state,"batch_id"));
        var capability=EngineStore.object(state.get("admission_json")).get("activeDice");
        if(!(capability instanceof Map<?,?> m) || !Objects.equals(m.get("version"),1) || !Objects.equals(m.get("rerollTimeoutSeconds"),120)
                || !Boolean.TRUE.equals(m.get("sweetiePersonalTurnChain")) || !Objects.equals(m.get("businessTypes"),List.of("QUEST","WORK","PARTNER_RECRUIT")))
            throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"缺少本局完整主动投骰能力快照");
        return true;
    }
    private static Map<String,Object> deckCapability(){return Map.of("version",1,"kinds",List.of("QUEST","ITEM","TREASURE","PARTNER"),"recycleOnEmpty",true,"shuffleReturnedWithDeck",true,"repeatInstances",true);}
    public static boolean deckLifecycle(Map<String,Object> state){
        requireBatch(EngineStore.s(state,"batch_id"));
        if(!Objects.equals(EngineStore.object(state.get("admission_json")).get("deckLifecycle"),deckCapability()))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"缺少本局牌堆生命周期快照");
        return true;
    }
    private static Map<String,Object> publicShopCapability(){return Map.of("version",1,"scope","GAME","capacity",3,"initializeOnce",true);}
    public static boolean publicShop(Map<String,Object> state){
        requireBatch(EngineStore.s(state,"batch_id"));
        if(!Objects.equals(EngineStore.object(state.get("admission_json")).get("publicShop"),publicShopCapability()))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"缺少本局公共商店能力快照");
        return true;
    }
    public static boolean partnerRecruitment(Map<String,Object> state){requireBatch(EngineStore.s(state,"batch_id"));return true;}
    // 运行协议能力独立于伙伴、地图及任务提交版本；不回写已有局的准入快照。
    public static boolean serverDice(Map<String,Object> state){return activeDice(state);}
}
