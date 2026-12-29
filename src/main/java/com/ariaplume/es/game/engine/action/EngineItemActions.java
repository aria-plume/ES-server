package com.ariaplume.es.game.engine.action;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.pending.PendingQueue;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.pending.PendingParameters.number;

@Service
public class EngineItemActions {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.RuntimeRestrictions restrictions;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.resource.EngineInventory inventory;

    @org.springframework.beans.factory.annotation.Autowired private EngineItemUseEligibility useEligibility;
    @org.springframework.beans.factory.annotation.Autowired private EngineThunderclouds clouds;
    @org.springframework.beans.factory.annotation.Autowired private EnginePartnerToken token;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    @org.springframework.beans.factory.annotation.Autowired private EngineApplePie applePie;
    @org.springframework.beans.factory.annotation.Autowired private EnginePaperPen paperPen;
    @org.springframework.beans.factory.annotation.Autowired private EngineItemState itemState;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.reward.EngineItemChoices choices;
    private final EngineStore store;private final EngineFacts facts;private final PendingQueue rewards;private final EngineDecks decks;
    public EngineItemActions(EngineStore store,EngineFacts facts,PendingQueue rewards,EngineDecks decks){this.store=store;this.facts=facts;this.rewards=rewards;this.decks=decks;}
    public Map<String,Object> owned(long gameId,long playerId,long instance) {
        var row=store.optional("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND id=? AND location IN('HAND','EQUIPPED')",gameId,playerId,instance);
        if(row==null)throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED,"道具不属于当前玩家或已不可用");
        store.admitted(gameId,ResourceKind.ITEM,n(row,"item_id"));return row;
    }
    public void item(long gameId,long playerId,String action,Map<String,Object> payload) {
        if(Set.of("USE_ITEM","PLAY_ITEM").contains(action))useEligibility.require(gameId,playerId,action,payload);
        long id=number(payload,"playerItemId");var owned=owned(gameId,playerId,id);var config=store.admitted(gameId,ResourceKind.ITEM,n(owned,"item_id"));
        var organizing=rewards.head(gameId);boolean forced=organizing!=null && "FORCED_ORGANIZE".equals(s(organizing,"kind")) && n(organizing,"player_id")==playerId && Set.of("DISCARD_ITEM","UNEQUIP_ITEM").contains(action);
        if(EngineItemRules.NEW_ITEMS.contains(n(config,"id")))EngineItemRules.verifyNew(config);
        if(EngineItemRules.NEXT_ITEMS.containsKey(n(config,"id")))EngineItemRules.verifyNext(config);
        if(EngineThreeItemRules.EFFECTS.containsKey(n(config,"id")))EngineThreeItemRules.verify(config);
        if(EngineTheftItemRules.EFFECTS.containsKey(n(config,"id")))EngineTheftItemRules.verify(config);
        if(EngineCloudTokenRules.EFFECTS.containsKey(n(config,"id")))EngineCloudTokenRules.verify(config);
        if(EngineItemRules.RELIC_EFFECTS.containsKey(n(config,"id")))EngineItemRules.verifyRelic(config);
        String type=s(config,"item_type"),from=s(owned,"location");
        if(action.equals("PLAY_ITEM"))action=type.equals("EQUIPMENT")?"EQUIP_ITEM":"USE_ITEM";
        String to;
        switch(action) {
            case "EQUIP_ITEM" -> {
                if(!type.equals("EQUIPMENT") || !from.equals("HAND"))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE);
                String projected=itemState.equipReason(gameId,playerId,id,store.rows("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND location='EQUIPPED'",gameId,playerId).size()>=2?number(payload,"replacePlayerItemId"):null);
                if(projected!=null)throw new BusinessException(ErrorCode.GAME_REWARD_CAPACITY,projected);
                if(store.rows("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND location='EQUIPPED'",gameId,playerId).size()>=2) {
                    long replaced=number(payload,"replacePlayerItemId");var original=owned(gameId,playerId,replaced);
                    if(!"EQUIPPED".equals(s(original,"location")))throw new BusinessException(ErrorCode.PARAM_INVALID);
                    markOnce(gameId,playerId,"UNEQUIP_MANUAL");change(gameId,playerId,original,"HAND","ITEM_UNEQUIPPED");
                }
                to="EQUIPPED";
            }
            case "UNEQUIP_ITEM" -> {
                if(!from.equals("EQUIPPED"))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE);
                if(!forced)markOnce(gameId,playerId,"UNEQUIP_MANUAL");to="HAND";
            }
            case "USE_ITEM" -> {
                if(n(config,"id")==1024){clouds.place(gameId,playerId,owned,payload);to="DISCARD";break;}
                if(n(config,"id")==1029){token.start(gameId,playerId,owned,payload);to="DISCARD";break;}
                if(!EngineItemRules.usable(config) || !from.equals("HAND"))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"该道具不能使用；奖杯仅成功出售时获得声望");
                if(n(config,"id")==1019){applePie.use(gameId,playerId,owned,payload);to="DISCARD";break;}
                if(n(config,"id")==1022){paperPen.transfer(gameId,playerId,payload);to="DISCARD";break;}
                if(n(config,"id")==1012){itemState.addRefreshes(gameId,playerId,id);to="DISCARD";break;}
                if(n(config,"id")==1031){choices.telescope(gameId,playerId,id);to="DISCARD";break;}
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
            case "DISCARD_ITEM" -> to="DISCARD";
            default -> throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED);
        }
        change(gameId,playerId,owned,to,switch(action){case "EQUIP_ITEM"->"ITEM_EQUIPPED";case "UNEQUIP_ITEM"->"ITEM_UNEQUIPPED";case "USE_ITEM"->"ITEM_USED";default->"ITEM_DISCARDED";});
        if(!forced)itemState.validateHoldings(gameId,playerId);
    }
    public void change(long gameId,long playerId,Map<String,Object> owned,String to,String event) {
        if("EQUIPPED".equals(s(owned,"location")) && !"EQUIPPED".equals(to))itemState.leftEquipment(gameId,playerId,n(owned,"id"));
        store.changed("UPDATE player_item SET location=? WHERE id=? AND game_id=? AND player_id=? AND location=?",to,n(owned,"id"),gameId,playerId,s(owned,"location"));
        if(owned.get("item_card_id")!=null){
            {
                if(to.equals("DISCARD"))decks.lifecycle().discard(gameId,DeckKind.ITEM,n(owned,"item_card_id"),s(owned,"location"),playerId,event,Map.of("playerItemId",n(owned,"id")));
                else decks.lifecycle().transition(gameId,DeckKind.ITEM,n(owned,"item_card_id"),s(owned,"location"),to,Map.of("owner_player_id",playerId,"player_item_id",n(owned,"id")));
            }
        }
        var data=new LinkedHashMap<String,Object>();data.put("gameItemCardId",owned.get("item_card_id"));data.put("fromLocation",s(owned,"location"));data.put("toLocation",to);
        if(EngineItemRules.RELIC_EFFECTS.containsKey(n(owned,"item_id")))data.put("reviewStatus","UNREVIEWED_LOCAL");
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
    private void requirePurchasable(long game,long player,Map<String,Object> row) {
        if(restrictions.forbiddenShopCard(game,player,n(row,"item_card_id")))
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"当前反派不能购买这张实卡");
    }
    public void buy(long gameId,long playerId,long shelfId) {
        long cell=shopCell(gameId,playerId);
        var shelf=decks.shopRows(gameId,cell).stream().filter(row->n(row,"id")==shelfId).findFirst().orElse(null);
        if(shelf==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"商品不存在或不在当前商店");
        requirePurchasable(gameId,playerId,shelf);
        var config=store.admitted(gameId,ResourceKind.ITEM,n(shelf,"item_id"));
        String receiving=itemState.receiveReason(gameId,playerId,n(shelf,"item_id"));if(receiving!=null)throw new BusinessException(ErrorCode.GAME_REWARD_CAPACITY,receiving);
        facts.resource(gameId,playerId,"SOCIAL",-1,"SHOP_BUY",Map.of("shelfSlotId",shelfId));
        facts.resource(gameId,playerId,"COINS",-(int)n(config,"buy_price"),"SHOP_BUY",Map.of("shelfSlotId",shelfId,"itemId",n(config,"id"),"gameItemCardId",n(shelf,"item_card_id")));
        long acquired=inventory.acquireItem(gameId,playerId,n(shelf,"item_card_id"),n(shelf,"item_id"),"SHELF","SHOP_BUY");
        publicOperations.purchased(gameId,playerId,shelf,acquired,false);
        store.changed("DELETE FROM shop_shelf WHERE id=? AND game_id=?",shelfId,gameId);reveal(gameId,playerId,cell);
    }
    public void sell(long gameId,long playerId,long instance) {
        shopCell(gameId,playerId);var owned=owned(gameId,playerId,instance);var item=store.admitted(gameId,ResourceKind.ITEM,n(owned,"item_id"));
        var sale=EngineItemRules.sale(item);
        if(sale==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,
                n(item,"id")==1039?"出售文物须选择金币或声望":"该道具没有普通售价");
        if(EngineItemRules.RELIC_EFFECTS.containsKey(n(item,"id")))EngineItemRules.verifyRelic(item);
        facts.resource(gameId,playerId,"SOCIAL",-sale.socialCost(),"SHOP_SELL",Map.of("playerItemId",instance));
        change(gameId,playerId,owned,"DISCARD","ITEM_SOLD");
        facts.resource(gameId,playerId,"COINS",sale.coins(),"SHOP_SELL",Map.of("playerItemId",instance));
        itemState.validateHoldings(gameId,playerId);
    }
    // 扣放实卡不属于手牌或装备；只给调用方新实例号，不透出牌底和牌序。
    public Map<String,Object> placeFashion(long game,long player,long partner,long check){
        return placeFashion(game,player,"RARITY_FASHION",Map.of("playerPartnerId",partner,"checkId",check));
    }

    // UNREVIEWED_LOCAL：037 必须对应本人的已提交任务及真实成功判定，不伪造瑞瑞实例。
    public Map<String,Object> placeQuestFashion(long game,long player,long playerQuestId,long checkId){
        var quest=store.optional("""
                SELECT q.quest_id FROM player_quest q JOIN pending_game_check c
                  ON c.game_id=q.game_id AND c.player_id=q.player_id AND c.player_quest_id=q.id AND c.quest_id=q.quest_id
                 WHERE q.game_id=? AND q.player_id=? AND q.id=? AND q.status='COMPLETED'
                   AND c.id=? AND c.source_type='V2_QUEST' AND c.status='COMPLETED' AND c.success=1
                """,game,player,playerQuestId,checkId);
        if(quest==null || !"OFFICIAL_QUEST_037".equals(s(store.admitted(game,ResourceKind.QUEST,n(quest,"quest_id")),"quest_code")))
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"时装缺少本人任务和成功判定依据");
        return placeFashion(game,player,"QUEST_037_FASHION",Map.of("playerQuestId",playerQuestId,"checkId",checkId,
                "source","QUEST_037_FASHION","reviewStatus","UNREVIEWED_LOCAL"));
    }

    private Map<String,Object> placeFashion(long game,long player,String source,Map<String,Object> evidence){
        var drawn=decks.lifecycle().draw(game,DeckKind.ITEM,1,player,source);
        if(drawn.isEmpty())return Map.of("fashionCreated",false,"reason","DECK_INSUFFICIENT");
        var card=drawn.get(0);
        long fashion=store.insert("INSERT INTO player_item(game_id,player_id,item_id,item_card_id,location,source_tag) VALUES(?,?,?,?,'FASHION',?)",
                game,player,n(card,"item_id"),n(card,"id"),source);
        decks.lifecycle().transition(game,DeckKind.ITEM,n(card,"id"),"PENDING","FASHION",
                Map.of("owner_player_id",player,"player_item_id",fashion));
        var data=new LinkedHashMap<>(evidence);data.put("fashionId",fashion);
        facts.event(game,player,"FASHION_PLACED","PLAYER_ITEM",fashion,"FASHION",fashion,"SUCCESS","FASHION",1,data);
        return Map.of("fashionCreated",true,"fashionId",fashion);
    }

    public List<Long> fashionIds(long game,long player){
        return store.rows("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND location='FASHION' AND source_tag IN('RARITY_FASHION','QUEST_037_FASHION') ORDER BY id",
                game,player).stream().map(row->n(row,"id")).toList();
    }

    public Map<String,Object> sellFashion(long game,long player,long fashion,String reward){
        shopCell(game,player);
        int amount=switch(reward){
            case "PRESTIGE" -> 2;
            case "COINS" -> 4;
            default -> throw new BusinessException(ErrorCode.PARAM_INVALID,"请选择时装售价");
        };
        var owned=store.optional("""
                SELECT p.item_card_id FROM player_item p JOIN game_item_card c
                  ON c.game_id=p.game_id AND c.owner_player_id=p.player_id AND c.player_item_id=p.id
                 AND c.id=p.item_card_id AND c.item_id=p.item_id AND c.card_status='FASHION'
                 WHERE p.game_id=? AND p.player_id=? AND p.id=? AND p.location='FASHION' AND p.source_tag IN('RARITY_FASHION','QUEST_037_FASHION')
                """,game,player,fashion);
        if(owned==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"扣放时装已售出或不属于你");
        var details=Map.<String,Object>of("fashionId",fashion,"reward",reward,"amount",amount);
        facts.resource(game,player,"SOCIAL",-1,"SHOP_SELL",details);
        store.changed("UPDATE player_item SET location='DISCARD' WHERE game_id=? AND player_id=? AND id=? AND location='FASHION'",game,player,fashion);
        decks.lifecycle().discard(game,DeckKind.ITEM,n(owned,"item_card_id"),"FASHION",player,"FASHION_SOLD",details);
        facts.event(game,player,"FASHION_SOLD","PLAYER_ITEM",fashion,"FASHION",fashion,"SUCCESS","FASHION",-1,details);
        facts.resource(game,player,reward,amount,"FASHION_SALE",details);
        return details;
    }
    public void buyReserved(long game,long player,long reservation){
        shopCell(game,player);
        var row=store.optional("SELECT * FROM player_reserved_shop_item WHERE game_id=? AND id=? AND player_id=? AND status='ACTIVE'",game,reservation,player);
        if(row==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"预留商品不存在、已售出或不属于你");
        requirePurchasable(game,player,row);
        String receiving=itemState.reservedReceiveReason(game,player,row);if(receiving!=null)throw new BusinessException(ErrorCode.GAME_REWARD_CAPACITY,receiving);
        facts.resource(game,player,"SOCIAL",-1,"SHOP_BUY",Map.of("reservedItemId",reservation));
        facts.resource(game,player,"COINS",-(int)n(row,"buy_price"),"SHOP_BUY",Map.of("reservedItemId",reservation,"itemId",n(row,"item_id"),"gameItemCardId",n(row,"item_card_id")));
        long acquired=inventory.acquireItem(game,player,n(row,"item_card_id"),n(row,"item_id"),"RESERVED","SHOP_BUY");
        store.changed("UPDATE player_reserved_shop_item SET status='PURCHASED' WHERE id=? AND game_id=? AND player_id=? AND status='ACTIVE'",reservation,game,player);
        publicOperations.purchased(game,player,row,acquired,true);
    }
    public void refresh(long gameId,long playerId) {
        long cell=shopCell(gameId,playerId);var refreshable=refreshableShelves(gameId,playerId);
        if(refreshable.isEmpty())throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"当前没有可刷新的商品");
        if(!itemState.consumeRefresh(gameId,playerId))facts.resource(gameId,playerId,"SOCIAL",-2,"SHOP_REFRESH",Map.of());
        for(var shelf:refreshable) {
            decks.lifecycle().discard(gameId,DeckKind.ITEM,n(shelf,"item_card_id"),"SHELF",playerId,"SHOP_REFRESH",Map.of("shelfId",n(shelf,"id")));
            store.changed("DELETE FROM shop_shelf WHERE id=? AND game_id=?",n(shelf,"id"),gameId);
            facts.event(gameId,playerId,"ITEM_DISCARDED","ITEM_CARD",n(shelf,"item_card_id"),"ITEM",n(shelf,"item_id"),"SUCCESS","CARD_STATUS",null,Map.of("source","SHOP_REFRESH"));
        }
        reveal(gameId,playerId,cell);
        facts.event(gameId,playerId,"SHOP_REFRESHED","CELL",cell,"SHOP",null,"SUCCESS",null,null,Map.of());
    }
    // 黑晶王自己的爱心保留原槽/原实卡；其他玩家不受此保护限制。
    private List<Map<String,Object>> refreshableShelves(long game,long player){return decks.shopRows(game,n(store.player(game,player),"current_cell_id")).stream().filter(s->!restrictions.forbiddenShopCard(game,player,n(s,"item_card_id"))).toList();}
    public String refreshReason(long game,long player){try{shopCell(game,player);return refreshableShelves(game,player).isEmpty()?"当前没有可刷新的商品":null;}catch(BusinessException unavailable){return unavailable.getMessage();}}
    private void reveal(long gameId,long playerId,long cell) {
        for(var shelf:decks.replenishShop(gameId,cell))facts.event(gameId,playerId,"SHOP_OFFER_REVEALED","SHOP_SHELF",n(shelf,"shelfId"),"ITEM",n(shelf,"itemId"),"SUCCESS","CARD_STATUS",null,shelf);
    }
}
