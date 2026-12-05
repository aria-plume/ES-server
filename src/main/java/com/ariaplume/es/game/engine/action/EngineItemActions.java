package com.ariaplume.es.game.engine.action;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.reward.EngineRewards;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.reward.EngineRewards.number;

@Service
public class EngineItemActions {
    private final EngineStore store;private final EngineFacts facts;private final EngineRewards rewards;private final EngineDecks decks;
    public EngineItemActions(EngineStore store,EngineFacts facts,EngineRewards rewards,EngineDecks decks){this.store=store;this.facts=facts;this.rewards=rewards;this.decks=decks;}
    public Map<String,Object> owned(long gameId,long playerId,long instance) {
        var row=store.optional("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND id=? AND location IN('HAND','EQUIPPED')",gameId,playerId,instance);
        if(row==null)throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED,"道具不属于当前玩家或已不可用");
        store.admitted(gameId,ResourceKind.ITEM,n(row,"item_id"));return row;
    }
    public void item(long gameId,long playerId,String action,Map<String,Object> payload) {
        long id=number(payload,"playerItemId");var owned=owned(gameId,playerId,id);var config=store.admitted(gameId,ResourceKind.ITEM,n(owned,"item_id"));
        String type=s(config,"item_type"),from=s(owned,"location");
        if(action.equals("PLAY_ITEM"))action=type.equals("EQUIPMENT")?"EQUIP_ITEM":"USE_ITEM";
        String to;
        switch(action) {
            case "EQUIP_ITEM" -> {
                if(!type.equals("EQUIPMENT") || !from.equals("HAND"))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE);
                if(store.rows("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND location='EQUIPPED'",gameId,playerId).size()>=2) {
                    long replaced=number(payload,"replacePlayerItemId");var original=owned(gameId,playerId,replaced);
                    if(!"EQUIPPED".equals(s(original,"location")))throw new BusinessException(ErrorCode.PARAM_INVALID);
                    markOnce(gameId,playerId,"UNEQUIP_MANUAL");change(gameId,playerId,original,"HAND","ITEM_UNEQUIPPED");
                }
                to="EQUIPPED";
            }
            case "UNEQUIP_ITEM" -> {
                if(!from.equals("EQUIPPED"))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE);
                markOnce(gameId,playerId,"UNEQUIP_MANUAL");to="HAND";
            }
            case "USE_ITEM" -> {
                if(!type.equals("CONSUMABLE") || !from.equals("HAND"))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE);
                if(n(config,"id")==1017)EngineItemRules.verifyPotion(config);
                long turn=n(store.clock(gameId,playerId),"personal_turn_no");int duration=(int)n(config,"attribute_duration_value");
                if(!"TURN".equals(s(config,"attribute_duration_type")) || duration<1)throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"消耗品持续规则未核定");
                var delta=new LinkedHashMap<String,Object>();
                for(String key:com.ariaplume.es.game.engine.attribute.AttributeCalculator.KEYS)delta.put(key,n(config,"attr_"+key+"_delta"));
                var source=new LinkedHashMap<String,Object>();source.put("itemId",n(config,"id"));source.put("playerItemId",id);
                source.put("gameItemCardId",owned.get("item_card_id"));source.put("operationId",com.ariaplume.es.history.service.GameOperationEventScope.current().operationId());
                source.put("durationBasis","PERSONAL_TURN");var effectPayload=new LinkedHashMap<>(delta);effectPayload.put("source",source);
                long effect=store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,expires_personal_turn,status) VALUES(?,?,?,?,'PASSIVE',0,?,?,?,'ACTIVE')",
                        gameId,playerId,"ITEM_ATTRIBUTE", "ITEM:"+id,json(effectPayload),turn,Math.addExact(turn,duration-1L));
                facts.event(gameId,playerId,"EFFECT_APPLIED","EFFECT",effect,"ITEM",n(config,"id"),"SUCCESS","ATTRIBUTE_EFFECT",null,Map.of("playerItemId",id,"startsPersonalTurn",turn,"expiresPersonalTurn",Math.addExact(turn,duration-1L),"attributes",delta,"itemSource",source));
                to="DISCARD";
            }
            case "DISCARD_ITEM" -> {markOnce(gameId,playerId,"DISCARD_MANUAL");to="DISCARD";}
            default -> throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED);
        }
        change(gameId,playerId,owned,to,switch(action){case "EQUIP_ITEM"->"ITEM_EQUIPPED";case "UNEQUIP_ITEM"->"ITEM_UNEQUIPPED";case "USE_ITEM"->"ITEM_USED";default->"ITEM_DISCARDED";});
    }
    public void change(long gameId,long playerId,Map<String,Object> owned,String to,String event) {
        store.changed("UPDATE player_item SET location=? WHERE id=? AND game_id=? AND player_id=? AND location=?",to,n(owned,"id"),gameId,playerId,s(owned,"location"));
        if(owned.get("item_card_id")!=null){
            if(decks.unified(gameId)){
                if(to.equals("DISCARD"))decks.lifecycle().discard(gameId,DeckKind.ITEM,n(owned,"item_card_id"),s(owned,"location"),playerId,event,Map.of("playerItemId",n(owned,"id")));
                else decks.lifecycle().transition(gameId,DeckKind.ITEM,n(owned,"item_card_id"),s(owned,"location"),to,Map.of("owner_player_id",playerId,"player_item_id",n(owned,"id")));
            }else store.changed("UPDATE game_item_card SET card_status=?,discard_reason=? WHERE id=? AND game_id=? AND owner_player_id=?",to,to.equals("DISCARD")?event:null,n(owned,"item_card_id"),gameId,playerId);
        }
        var data=new LinkedHashMap<String,Object>();data.put("gameItemCardId",owned.get("item_card_id"));data.put("fromLocation",s(owned,"location"));data.put("toLocation",to);
        facts.event(gameId,playerId,event,"PLAYER_ITEM",n(owned,"id"),"ITEM",n(owned,"item_id"),"SUCCESS","ITEM_LOCATION",null,data);
    }
    private void markOnce(long gameId,long playerId,String code) {
        long turn=n(store.clock(gameId,playerId),"personal_turn_no");
        if(!store.rows("SELECT id FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=? AND effect_code=?",gameId,playerId,turn,code).isEmpty())throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"本个人回合已使用该整理次数");
        store.insert("INSERT INTO game_phase_execution(game_id,player_id,personal_turn_no,phase,effect_code,priority,status) VALUES(?,?,?,'MIDDLE',?,0,'DONE')",gameId,playerId,turn,code);
    }
    private long shopCell(long gameId,long playerId) {
        long cell=n(store.player(gameId,playerId),"current_cell_id");
        if(!tag(store.config(gameId,ResourceKind.CELL,cell),"SHOP"))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"当前位置不是商店");return cell;
    }
    public void buy(long gameId,long playerId,long shelfId) {
        long cell=shopCell(gameId,playerId);
        var shelf=decks.shopRows(gameId,cell).stream().filter(row->n(row,"id")==shelfId).findFirst().orElse(null);
        if(shelf==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"商品不存在或不在当前商店");
        var config=store.admitted(gameId,ResourceKind.ITEM,n(shelf,"item_id"));
        if(rewards.itemCount(gameId,playerId)>=rewards.capacity(gameId,playerId))throw new BusinessException(ErrorCode.GAME_REWARD_CAPACITY);
        facts.resource(gameId,playerId,"SOCIAL",-1,"SHOP_BUY",Map.of("shelfSlotId",shelfId));
        facts.resource(gameId,playerId,"COINS",-(int)n(config,"buy_price"),"SHOP_BUY",Map.of("shelfSlotId",shelfId,"itemId",n(config,"id"),"gameItemCardId",n(shelf,"item_card_id")));
        rewards.acquireItem(gameId,playerId,n(shelf,"item_card_id"),n(shelf,"item_id"),"SHELF","SHOP_BUY");
        store.changed("DELETE FROM shop_shelf WHERE id=? AND game_id=?",shelfId,gameId);reveal(gameId,playerId,cell);
    }
    public void sell(long gameId,long playerId,long instance) {
        shopCell(gameId,playerId);var owned=owned(gameId,playerId,instance);var item=store.admitted(gameId,ResourceKind.ITEM,n(owned,"item_id"));
        facts.resource(gameId,playerId,"SOCIAL",-1,"SHOP_SELL",Map.of("playerItemId",instance));
        change(gameId,playerId,owned,"DISCARD","ITEM_SOLD");
        facts.resource(gameId,playerId,"COINS",(int)n(item,"sell_price"),"SHOP_SELL",Map.of("playerItemId",instance));
    }
    public void refresh(long gameId,long playerId) {
        long cell=shopCell(gameId,playerId);facts.resource(gameId,playerId,"SOCIAL",-2,"SHOP_REFRESH",Map.of());
        for(var shelf:decks.shopRows(gameId,cell)) {
            if(decks.unified(gameId))decks.lifecycle().discard(gameId,DeckKind.ITEM,n(shelf,"item_card_id"),"SHELF",playerId,"SHOP_REFRESH",Map.of("shelfId",n(shelf,"id")));
            else store.changed("UPDATE game_item_card SET card_status='DISCARD',shop_shelf_id=NULL,discard_reason='SHOP_REFRESH' WHERE id=? AND game_id=? AND card_status='SHELF'",n(shelf,"item_card_id"),gameId);
            store.changed("DELETE FROM shop_shelf WHERE id=? AND game_id=?",n(shelf,"id"),gameId);
            facts.event(gameId,playerId,"ITEM_DISCARDED","ITEM_CARD",n(shelf,"item_card_id"),"ITEM",n(shelf,"item_id"),"SUCCESS","CARD_STATUS",null,Map.of("source","SHOP_REFRESH"));
        }
        reveal(gameId,playerId,cell);
        facts.event(gameId,playerId,"SHOP_REFRESHED","CELL",cell,"SHOP",null,"SUCCESS",null,null,Map.of());
    }
    private void reveal(long gameId,long playerId,long cell) {
        for(var shelf:decks.replenishShop(gameId,cell))facts.event(gameId,playerId,"SHOP_OFFER_REVEALED","SHOP_SHELF",n(shelf,"shelfId"),"ITEM",n(shelf,"itemId"),"SUCCESS","CARD_STATUS",null,shelf);
    }
}
