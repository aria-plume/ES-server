package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.attribute.AttributeCalculator;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 按已审核卡逐项校验；1017之外不把ROUND配置解释成个人回合。
public final class EngineItemRules {
    private EngineItemRules() { }
    public static final String TROPHY="TROPHY_SELL_GAIN_PRESTIGE_2";
    public static final String HEADPHONES="HEADPHONES_DOUBLE_EQUIPMENT_POSITIVE_ATTR";
    // 保留含PLUS_1的历史效果身份；负重数值统一按本次核定的每件+2，不解析标识文字。
    public static final int TRAILER_BASE_LOAD_BONUS=2;
    public static final Set<Long> NEW_ITEMS=Set.of(1004L,1008L,1009L,1014L,1016L,1020L,1023L,1027L);
    public static final Map<Long,String> NEXT_ITEMS=Map.of(1007L,"PET_NO_PARTNER_ALL_ATTR_PLUS_1_PARTNER_SLOT_MINUS_1",1010L,"STORYBOOK_AFTER_QUEST_MAGIC_REVEAL",1011L,"STAFF_MAGIC_AS_ACTION_AND_GAP_TELEPORT",1012L,"MIC_FREE_SHOP_REFRESH_2",1015L,"TRAILER_LOAD_PLUS_1_NO_PARTNER_SWAP",1025L,"GLASSES_CHARM_GTE_5_CHECK_DIFFICULTY_MINUS_1",1030L,"GEM_SELL_DRAW_ITEMS_2",1031L,"TELESCOPE_PRIVATE_BUY_REMOVED_SHOP_ITEM");
    // UNREVIEWED_LOCAL：调查装备沿用真实装备增量，调查消耗品只能从各自的业务入口提交。
    public static final Map<Long,String> RELIC_EFFECTS=Map.of(
            1033L,"BADGE_TURN_START_SPEND_ALL_ACTION_MOVE_ANYWHERE",
            1034L,"TWILIGHT_SCEPTER_NO_PARTNER_CHECK_DIFFICULTY_MINUS_1",
            1035L,"SOUND_SYSTEM_PARTNER_POINT_GAIN_DJ_OCTAVIA",
            1036L,"HARMONY_SOURCE_DEFEAT_VILLAIN_GAIN_PRESTIGE_10",
            1037L,"WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE",
            1038L,"JUICER_TURN_START_GAIN_COINS_2",
            1039L,"RELIC_SELL_CHOOSE_PRESTIGE_5_OR_COINS_15");
    public static boolean usable(Map<String,Object> item){
        long id=n(item,"id");
        return "CONSUMABLE".equals(s(item,"item_type")) && !RELIC_EFFECTS.containsKey(id)
                && !Set.of(1021L,1023L,1030L).contains(id);
    }
    public static boolean ordinarySale(long itemId){return itemId!=1038 && itemId!=1039;}
    public static final int SALE_SOCIAL_COST=1;
    public record SalePreview(int coins,int socialCost,int prestige,int pendingItemCount) {}
    public static SalePreview sale(Map<String,Object> item){
        long id=n(item,"id");
        if(!ordinarySale(id) || item.get("sell_price")==null)return null;
        return new SalePreview(Math.toIntExact(n(item,"sell_price")),SALE_SOCIAL_COST,id==1023?2:0,id==1030?2:0);
    }
    public static void verifyRelic(Map<String,Object> item){
        long id=n(item,"id");
        boolean consumable=Set.of(1035L,1036L,1039L).contains(id);
        if(!RELIC_EFFECTS.containsKey(id) || !RELIC_EFFECTS.get(id).equals(s(item,"special_effect_id"))
                || !(consumable?"CONSUMABLE":"EQUIPMENT").equals(s(item,"item_type"))
                || !"INVESTIGATION".equals(s(item,"deck_type")))newFailure(id,"调查道具类型、效果或牌堆不符");
        if(n(item,"enabled")!=1 || item.get("purchasable")==null || n(item,"purchasable")!=0
                || !equalsNumber(item.get("deck_copy_count"),1) || item.get("buy_price")!=null
                || (ordinarySale(id)?!equalsNumber(item.get("sell_price"),5):item.get("sell_price")!=null))
            newFailure(id,"调查道具数量或价格不符");
        for(String key:AttributeCalculator.KEYS){
            int expected=id==1034?1:id==1037 && "mind".equals(key)?-2:0;
            if(!equalsNumber(item.get("attr_"+key+"_delta"),expected))newFailure(id,"调查装备属性不符："+key);
        }
        for(String key:List.of("attribute_duration_type","attribute_duration_value","effect_type","effect_attribute","effect_value","effect_config"))
            if(item.get(key)!=null)newFailure(id,"调查道具存在未知附加规则："+key);
    }
    public static void verifyNext(Map<String,Object> item){
        long id=n(item,"id");if(!NEXT_ITEMS.containsKey(id))throw new IllegalArgumentException("不是本批道具");
        boolean consumable=Set.of(1012L,1030L,1031L).contains(id);int price=Set.of(1012L,1031L).contains(id)?1:3;int sell=consumable?0:id==1007?1:2;
        if(!Objects.equals(s(item,"special_effect_id"),NEXT_ITEMS.get(id)) || !Objects.equals(s(item,"item_type"),consumable?"CONSUMABLE":"EQUIPMENT") || !"SHOP".equals(s(item,"deck_type")))newFailure(id,"类型、效果或牌堆错误");
        for(var e:Map.of("buy_price",price,"sell_price",sell,"deck_copy_count",2,"purchasable",1,"enabled",1).entrySet())if(!equalsNumber(item.get(e.getKey()),e.getValue()))newFailure(id,e.getKey()+"数值错误");
        for(String key:AttributeCalculator.KEYS)if(!equalsNumber(item.get("attr_"+key+"_delta"),id==1025&&key.equals("charm")?1:0))newFailure(id,"六维错误："+key);
        if(item.get("attribute_duration_type")!=null || item.get("attribute_duration_value")!=null)newFailure(id,"不支持的持续时间");
        for(String key:List.of("effect_type","effect_attribute","effect_value","effect_config"))if(item.get(key)!=null)newFailure(id,"存在未核定附加规则："+key);
    }
    public static boolean headphones(Map<String,Object> item){return n(item,"id")==1027 && HEADPHONES.equals(s(item,"special_effect_id"));}
    public static String trophyKey(long instance){return "TROPHY_SOLD:"+instance;}
    public static void verifyNew(Map<String,Object> item){
        long id=n(item,"id");if(!NEW_ITEMS.contains(id))throw new IllegalArgumentException("不是本批审核道具");
        boolean consumable=Set.of(1004L,1016L,1023L).contains(id);
        int price=id==1004?1:Set.of(1023L,1027L).contains(id)?3:2;
        int sell=consumable?0:id==1027?2:1;
        String special=id==1023?TROPHY:id==1027?HEADPHONES:null;
        if(!Objects.equals(s(item,"item_type"),consumable?"CONSUMABLE":"EQUIPMENT") || !"SHOP".equals(s(item,"deck_type"))
            || !Objects.equals(s(item,"special_effect_id"),special))newFailure(id,"类型、牌堆或特殊效果不符");
        for(var e:Map.of("buy_price",price,"sell_price",sell,"deck_copy_count",2,"purchasable",1,"enabled",1).entrySet())
            if(!equalsNumber(item.get(e.getKey()),e.getValue()))newFailure(id,"来源数值不符："+e.getKey());
        for(String key:AttributeCalculator.KEYS){
            int expected=id==1016?2:((id==1004&&key.equals("social"))||(id==1008&&key.equals("mind"))||(id==1020&&key.equals("charm")))?2:((id==1009&&key.equals("social"))||(id==1014&&key.equals("speed")))?1:0;
            if(!equalsNumber(item.get("attr_"+key+"_delta"),expected))newFailure(id,"六维增量不符："+key);
        }
        if(id==1004 || id==1016){
            if(!"TURN".equals(s(item,"attribute_duration_type")) || !equalsNumber(item.get("attribute_duration_value"),1))newFailure(id,"须包含使用当个人回合且仅持续一回合");
        }else if(item.get("attribute_duration_type")!=null || item.get("attribute_duration_value")!=null)newFailure(id,"不应有持续时间");
        for(String field:List.of("effect_type","effect_attribute","effect_value","effect_config"))if(item.get(field)!=null)newFailure(id,"存在未审核的附加规则："+field);
    }
    private static void newFailure(long id,String reason){throw new BusinessException(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,id+"道具配置错误："+reason);}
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
