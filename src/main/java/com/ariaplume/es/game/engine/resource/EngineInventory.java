package com.ariaplume.es.game.engine.resource;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineInventory {
 @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.RuntimeRestrictions restrictions;
 @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.partner.PartnerIdentity identities;
 @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.partner.PartnerTeam team;
 @org.springframework.beans.factory.annotation.Autowired private EngineStore store;
 @org.springframework.beans.factory.annotation.Autowired private EngineItemState itemState;
 @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineFacts facts;
 @org.springframework.beans.factory.annotation.Autowired private EngineDecks decks;
    public long acquireItem(long gameId,long playerId,long cardId,long itemId,String before,String source) {
        store.admitted(gameId,ResourceKind.ITEM,itemId);
        String reason=itemState.receiveReason(gameId,playerId,itemId);
        if(reason!=null)throw new BusinessException(ErrorCode.GAME_REWARD_CAPACITY,reason);
        long instance=store.insert("INSERT INTO player_item(game_id,player_id,item_id,item_card_id,location,source_tag) VALUES(?,?,?,?,'HAND',?)",gameId,playerId,itemId,cardId,source);
        var bind=new LinkedHashMap<String,Object>();bind.put("owner_player_id",playerId);bind.put("player_item_id",instance);bind.put("shop_shelf_id",null);decks.lifecycle().transition(gameId,DeckKind.ITEM,cardId,before,"HAND",bind);
        facts.event(gameId,playerId,"ITEM_ACQUIRED","PLAYER_ITEM",instance,"ITEM",itemId,"SUCCESS","ITEM",1,
                Map.of("source",source,"playerItemId",instance,"gameItemCardId",cardId,"fromStatus",before,"toStatus","HAND"));
        return instance;
    }
    public int itemCount(long gameId,long playerId) {return store.rows("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND location IN('HAND','EQUIPPED')",gameId,playerId).size();}
    public int capacity(long gameId,long playerId) {return itemState.capacity(gameId,playerId);}
    public boolean hasReceivableShopItem(long game,long player){
        if(decks.shopRows(game,n(store.player(game,player),"current_cell_id")).stream().anyMatch(row->!restrictions.forbiddenShopCard(game,player,n(row,"item_card_id")) && itemState.receiveReason(game,player,n(row,"item_id"))==null))return true;
        return store.rows("SELECT * FROM player_reserved_shop_item WHERE game_id=? AND player_id=? AND status='ACTIVE' ORDER BY id",game,player).stream().anyMatch(row->!restrictions.forbiddenShopCard(game,player,n(row,"item_card_id")) && itemState.reservedReceiveReason(game,player,row)==null);
    }
    public List<Map<String,Object>> organizeTargets(long game,long player){
        var result=new ArrayList<Map<String,Object>>();var held=store.rows("SELECT id,item_id,location FROM player_item WHERE game_id=? AND player_id=? AND location IN('HAND','EQUIPPED') ORDER BY id",game,player);
        for(var item:held)if(held.size()>itemState.capacity(game,player) || itemState.partnerSlotsUsed(game,player)<=itemState.partnerCapacity(game,player) || relieves(game,player,null,held,held.stream().filter(i->n(i,"id")!=n(item,"id")).toList()))result.add(Map.of("cardId",n(item,"id"),"playerItemId",n(item,"id"),"itemId",n(item,"item_id"),"location",s(item,"location")));
        if(itemState.partnerSlotsUsed(game,player)>itemState.partnerCapacity(game,player)){
            long next=result.stream().mapToLong(c->n(c,"cardId")).max().orElse(0)+1;
            for(var p:identities.held(game,player))if(relieves(game,player,n(p,"id"),held,held))result.add(Map.of("cardId",next++,"targetType","PARTNER","playerPartnerId",n(p,"id"),"partnerId",n(p,"partner_id"),"actionType","DISMISS_PARTNER","socialCost",0));
            for(var item:held)if("EQUIPPED".equals(s(item,"location"))){var after=new ArrayList<Map<String,Object>>();for(var row:held){var copy=new LinkedHashMap<>(row);if(n(row,"id")==n(item,"id"))copy.put("location","HAND");after.add(copy);}if(relieves(game,player,null,held,after))result.add(Map.of("cardId",next++,"targetType","ITEM","playerItemId",n(item,"id"),"itemId",n(item,"item_id"),"location","EQUIPPED","actionType","UNEQUIP_ITEM","socialCost",0));}
        }return result;
    }
    private boolean relieves(long game,long player,Long removed,List<Map<String,Object>> before,List<Map<String,Object>> after){var current=team.current(game,player);var projected=team.projected(game,player,null,removed,after);int oldSlots=Math.max(0,current.used()-current.capacity()),newSlots=Math.max(0,projected.used()-projected.capacity());int oldLoad=Math.max(0,before.size()-itemState.capacity(game,player)),newLoad=Math.max(0,after.size()-itemState.projectedLoadCapacity(game,player,removed,after));return newSlots<oldSlots && newLoad<=oldLoad;}
    public int partnerCount(long gameId,long playerId) {return itemState.partnerSlotsUsed(gameId,playerId);}
    public int realPartnerCount(long gameId,long playerId){return itemState.realPartners(gameId,playerId);}
    public String unavailable(long gameId,long playerId,String kind) {
        if(kind.equals("ITEM") && itemCount(gameId,playerId)>=capacity(gameId,playerId))return "负重已满，请先弃置旧道具或放弃奖励";
        if(kind.equals("PARTNER") && partnerCount(gameId,playerId)>=itemState.partnerCapacity(gameId,playerId))return "伙伴栏已满，领取时须选择付费替换旧伙伴，否则可放弃";
        return null;
    }
}
