package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 道具附加状态复用运行效果，仍由原对局锁和事务保护，不在查询时初始化。
@Service
public class EngineItemState {
    @org.springframework.beans.factory.annotation.Autowired private EngineEquipmentEligibility equipment;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.partner.PartnerTeam team;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.partner.PartnerIdentity identities;
    private final EngineStore store; private final EngineFacts facts;
    public EngineItemState(EngineStore store,@org.springframework.context.annotation.Lazy EngineFacts facts){this.store=store;this.facts=facts;}
    public List<Map<String,Object>> equipped(long game,long player){return equipment.effective(game,player);}
    public boolean effectActive(long game,long player,long instance){return equipment.active(game,player,instance);}
    public Map<String,Object> equipmentPresentation(long game,long player,Map<String,Object> item){return equipment.presentation(game,player,item);}
    public int equippedCount(long game,long player,long item){return (int)equipped(game,player).stream().filter(i->n(i,"item_id")==item).count();}
    public int realPartners(long game,long player){return identities.partnerCount(game,player);}
    public Map<String,Object> row(long game,long player,String code,String key){return store.optional("SELECT * FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code=? AND source_key=? AND status='ACTIVE'",game,player,code,code+":"+key);}
    public Map<String,Object> value(long game,long player,String code,String key){var row=row(game,player,code,key);return row==null?Map.of():object(row.get("payload_json"));}
    public void save(long game,long player,String code,String key,Map<String,Object> data,Long expires){
        var old=store.optional("SELECT * FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code=? AND source_key=?",game,player,code,code+":"+key);long turn=n(store.clock(game,player),"personal_turn_no");
        if(old==null)store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,expires_personal_turn,status) VALUES(?,?,?,?,'STATE',0,?,?,?,'ACTIVE')",game,player,code,code+":"+key,json(data),turn,expires);
        else store.changed("UPDATE game_runtime_effect SET payload_json=?,status='ACTIVE',starts_personal_turn=?,expires_personal_turn=? WHERE id=? AND game_id=? AND status=?",json(data),turn,expires,n(old,"id"),game,s(old,"status"));
    }
    public int freeRefreshes(long game,long player){long turn=n(store.clock(game,player),"personal_turn_no");return (int)n(value(game,player,"MIC_REFRESH","TURN:"+turn),"remaining");}
    public void addRefreshes(long game,long player,long instance){long turn=n(store.clock(game,player),"personal_turn_no");int before=freeRefreshes(game,player);save(game,player,"MIC_REFRESH","TURN:"+turn,Map.of("remaining",Math.addExact(before,2)),turn);facts.event(game,player,"SHOP_REFRESH_CREDITS_GAINED","PLAYER_ITEM",instance,"ITEM",1012L,"SUCCESS","REFRESH_CREDITS",2,Map.of("beforeValue",before,"afterValue",before+2,"source","MICROPHONE"));}
    public boolean consumeRefresh(long game,long player){int count=freeRefreshes(game,player);if(count==0)return false;long turn=n(store.clock(game,player),"personal_turn_no");save(game,player,"MIC_REFRESH","TURN:"+turn,Map.of("remaining",count-1),turn);facts.event(game,player,"SHOP_REFRESH_CREDITS_SPENT","PLAYER",player,"ITEM",1012L,"SUCCESS","REFRESH_CREDITS",-1,Map.of("beforeValue",count,"afterValue",count-1,"source","MICROPHONE"));return true;}
    public int trailerSpeed(long game,long player,long instance){return (int)n(value(game,player,"TRAILER_CONVERSION","ITEM:"+instance),"speedDelta");}
    private List<Map<String,Object>> held(long game,long player){return store.rows("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND location IN('HAND','EQUIPPED') ORDER BY id",game,player);}
    private int capacity(long game,long player,List<Map<String,Object>> effective,Set<Long> reset){int cap=(int)n(store.admitted(game,ResourceKind.CHARACTER,n(store.player(game,player),"initial_character_id")),"attr_strength")+com.ariaplume.es.game.engine.skill.CharacterSkillHandler.ownBonus(store,game,player,"strength");for(var i:effective)if(n(i,"item_id")==1015)cap+=EngineItemRules.TRAILER_BASE_LOAD_BONUS-(reset.contains(n(i,"id"))?0:trailerSpeed(game,player,n(i,"id")));return cap;}
    public int capacity(long game,long player){return capacity(game,player,equipped(game,player),Set.of());}
    public String category(long game,long player,Map<String,Object> owned){return com.ariaplume.es.game.engine.skill.CharacterSkillHandler.category(store,game,player,owned);}
    public int partnerSlotsUsed(long game,long player){return team.current(game,player).used();}
    public int partnerCapacity(long game,long player){return team.current(game,player).capacity();}
    public String rosterChangeReason(long game,long player,Long incoming,Long removed,Set<Long> paid){
        var held=held(game,player).stream().filter(i->!paid.contains(n(i,"id"))).toList();var projected=team.projected(game,player,incoming,removed,held);
        if(!projected.legal())return "PARTNER_CAPACITY_EXCEEDED";
        var effective=equipment.effective(game,player,held,Set.of(),projected.partners()==0,removed==null?Set.of():Set.of(removed));
        return held.size()>capacity(game,player,effective,Set.of())?"LOAD_CAPACITY_EXCEEDED":null;
    }
    public int projectedLoadCapacity(long game,long player,Long removed,List<Map<String,Object>> held){var projected=team.projected(game,player,null,removed,held);return capacity(game,player,equipment.effective(game,player,held,Set.of(),projected.partners()==0,removed==null?Set.of():Set.of(removed)),Set.of());}
    public String receiveReason(long game,long player,long item){
        return exchangeReason(game,player,null,item);
    }
    public String exchangeReason(long game,long player,Long payment,long item){
        var after=new ArrayList<>(held(game,player));
        if(payment!=null && !after.removeIf(i->n(i,"id")==payment))return "交换支付物已改变";
        after.add(Map.of("id",-1L,"item_id",item,"location","HAND"));
        return holdingsReason(game,player,after,Set.of());
    }
    public String reservedReceiveReason(long game,long player,Map<String,Object> row){
        if(n(row,"game_id")!=game || n(row,"player_id")!=player || !"ACTIVE".equals(s(row,"status")))return "预留商品不存在、已售出或不属于你";
        var config=store.admitted(game,ResourceKind.ITEM,n(row,"item_id"));
        if(store.optional("SELECT id FROM game_item_card WHERE game_id=? AND id=? AND item_id=? AND owner_player_id=? AND card_status='RESERVED'",game,n(row,"item_card_id"),n(row,"item_id"),player)==null)throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"预留实卡归属不一致");
        if(n(row,"buy_price")!=n(config,"buy_price"))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"预留商品价格与本局副本不一致");
        return receiveReason(game,player,n(row,"item_id"));
    }
    private String holdingsReason(long game,long player,List<Map<String,Object>> held,Set<Long> reset){
        var effective=equipment.effective(game,player,held,Set.of());
        if(!team.projected(game,player,null,null,held).legal())return "PARTNER_CAPACITY_EXCEEDED";
        return held.size()>capacity(game,player,effective,reset)?"LOAD_CAPACITY_EXCEEDED":null;
    }
    // 仅投影位置，不写库；被替换装备的兑换会按真实离开装备区规则撤销。
    public String equipReason(long game,long player,long instance,Long replacement){
        var held=held(game,player);var incoming=held.stream().filter(i->n(i,"id")==instance && "HAND".equals(s(i,"location"))).findFirst().orElse(null);
        if(incoming==null)return "HAND_REQUIRED";
        if(!"EQUIPMENT".equals(s(store.admitted(game,ResourceKind.ITEM,n(incoming,"item_id")),"item_type")))return "EQUIPMENT_REQUIRED";
        long count=held.stream().filter(i->"EQUIPPED".equals(s(i,"location"))).count();
        if(count>=2 && (replacement==null || held.stream().noneMatch(i->n(i,"id")==replacement && "EQUIPPED".equals(s(i,"location")))))return "REPLACEMENT_REQUIRED";
        var projected=new ArrayList<Map<String,Object>>();
        for(var item:held){var copy=new LinkedHashMap<>(item);if(n(item,"id")==instance)copy.put("location","EQUIPPED");else if(count>=2 && n(item,"id")==replacement)copy.put("location","HAND");projected.add(copy);}
        return holdingsReason(game,player,projected,count>=2?Set.of(replacement):Set.of());
    }
    public String equipAvailability(long game,long player,long instance){
        var physical=equipment.physical(game,player);
        if(physical.size()<2)return equipReason(game,player,instance,null);
        if(!store.rows("SELECT id FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=? AND effect_code='UNEQUIP_MANUAL'",game,player,n(store.clock(game,player),"personal_turn_no")).isEmpty())return "UNEQUIP_LIMIT_USED";
        String reason=null;
        for(var item:physical){reason=equipReason(game,player,instance,n(item,"id"));if(reason==null)return null;}
        return reason;
    }
    public void validateHoldings(long game,long player){
        String reason=holdingsReason(game,player,held(game,player),Set.of());
        if(reason!=null)throw new BusinessException(ErrorCode.GAME_REWARD_CAPACITY,"PARTNER_CAPACITY_EXCEEDED".equals(reason)?"宠物与伙伴合计超过伙伴栏，请先整理":"变更后负重不足，请先自行整理");
    }
    public void leftEquipment(long game,long player,long instance){var row=row(game,player,"TRAILER_CONVERSION","ITEM:"+instance);if(row!=null){store.changed("UPDATE game_runtime_effect SET status='REMOVED' WHERE id=? AND status='ACTIVE'",n(row,"id"));facts.event(game,player,"EFFECT_REMOVED","PLAYER_ITEM",instance,"ITEM",1015L,"SUCCESS","TRAILER_CONVERSION",null,Map.of("state",0,"speedDelta",0,"loadDelta",0));}
        for(var staff:store.rows("SELECT * FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code='STAFF_TURN' AND status='ACTIVE'",game,player))if(n(object(staff.get("payload_json")),"playerItemId")==instance){store.changed("UPDATE game_runtime_effect SET status='REMOVED' WHERE id=? AND status='ACTIVE'",n(staff,"id"));facts.event(game,player,"EFFECT_REMOVED","PLAYER_ITEM",instance,"ITEM",1011L,"SUCCESS","STAFF_GAP_AUTHORIZATION",null,Map.of("source","LEFT_EQUIPMENT"));}
    }
    public boolean staffReady(long game,long player){long turn=n(store.clock(game,player),"personal_turn_no");for(var effect:store.rows("SELECT * FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code='STAFF_TURN' AND starts_personal_turn=? AND expires_personal_turn=? AND status='ACTIVE'",game,player,turn,turn))if(equipped(game,player).stream().anyMatch(item->n(item,"id")==n(object(effect.get("payload_json")),"playerItemId") && n(item,"item_id")==1011))return true;return false;}
    public int glassesReduction(long game,long player,int charm){return charm>=5?equippedCount(game,player,1025):0;}
    public Map<String,Object> view(long game,long player){var result=new LinkedHashMap<String,Object>();result.put("freeShopRefreshes",freeRefreshes(game,player));result.put("loadCapacity",capacity(game,player));result.put("partnerSlotsUsed",partnerSlotsUsed(game,player));result.put("partnerCapacity",partnerCapacity(game,player));result.put("staffGapEnabled",staffReady(game,player));result.put("trailers",equipped(game,player).stream().filter(i->n(i,"item_id")==1015).map(i->{int delta=trailerSpeed(game,player,n(i,"id"));return Map.of("playerItemId",n(i,"id"),"state",delta==0?0:1,"speedDelta",delta,"loadDelta",-delta);}).toList());return result;}
}
