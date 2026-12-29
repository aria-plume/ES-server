package com.ariaplume.es.game.engine.reward;
import com.ariaplume.es.game.engine.pending.PendingQueue;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 已开放道具的选择仍使用同一持久化FIFO；不另建回合、商店或判定系统。
@Service
public class EngineItemChoices {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.RuntimeRestrictions restrictions;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.resource.EngineInventory inventory;


    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.EngineThunderclouds clouds;
    private final EngineStore store;private final EngineItemState states;private final EngineDecks decks;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private PendingQueue rewards;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineFacts facts;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.attribute.EngineAttributes attributes;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.check.EngineChecks checks;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.quest.EngineQuests quests;
    public EngineItemChoices(EngineStore store,EngineItemState states,EngineDecks decks){this.store=store;this.states=states;this.decks=decks;}
    public void telescope(long game,long player,long instance){
        var shelves=decks.shopRows(game,null);
        var candidates=shelves.stream().filter(s->!restrictions.forbiddenShopCard(game,player,n(s,"item_card_id"))).map(s->Map.<String,Object>of("cardId",n(s,"item_card_id"),"shelfSlotId",n(s,"id"),"itemId",n(s,"item_id"),"configuration",store.admitted(game,ResourceKind.ITEM,n(s,"item_id")))).toList();
        // 真正空货架仍是合法发动；只有货物全部受限时拒绝，不能绕过爱心保护。
        if(!shelves.isEmpty() && candidates.isEmpty())throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"没有可预留的商品");
        rewards.enqueue(game,player,"TELESCOPE","TELESCOPE",instance,candidates);
        facts.event(game,player,"TELESCOPE_STARTED","PLAYER_ITEM",instance,"ITEM",1031L,"SUCCESS",null,null,Map.of("candidateCount",candidates.size()));
    }
    public void turnStart(long game,long player){
        // 由阶段唯一执行键保护。所有法杖选项先入队，随后才是拖车。
        for(var item:states.equipped(game,player))if(n(item,"item_id")==1011)rewards.enqueue(game,player,"STAFF_START","STAFF_START",n(item,"id"),List.of(Map.of("cardId",n(item,"id"),"playerItemId",n(item,"id"),"useMagic",true,"actionPoints",attributes.calculate(game,player).highest().get("magic"))));
        if(states.realPartners(game,player)==0)for(var item:states.equipped(game,player))if(n(item,"item_id")==1015)rewards.enqueue(game,player,"TRAILER_START","TRAILER_START",n(item,"id"),trailerOptions(game,player,n(item,"id")));
    }
    private List<Map<String,Object>> trailerOptions(long game,long player,long id){
        if(states.realPartners(game,player)>0 || states.equipped(game,player).stream().noneMatch(item->n(item,"id")==id && n(item,"item_id")==1015))return List.of();
        int old=states.trailerSpeed(game,player,id),speed=attributes.calculate(game,player).highest().get("speed"),held=inventory.itemCount(game,player);
        var options=new ArrayList<Map<String,Object>>();int min=-(speed-old),max=states.capacity(game,player)+old-held;
        for(int delta=min;delta<=max;delta++)if(delta!=old)options.add(Map.of("cardId",options.size()+1L,"playerItemId",id,"speedDelta",delta,"loadDelta",-delta,"state",delta==0?0:1));return options;
    }
    public void refreshStartHead(long game){
        // 只在阶段/行动写事务内刷新；前一辆的选择和整理改变后，下一辆读取最新面板。
        var head=rewards.head(game);if(head==null || !"TRAILER_START".equals(s(head,"kind")))return;
        var options=trailerOptions(game,n(head,"player_id"),n(head,"source_id"));
        // 来源失效或没有可变更值时保留原队首供显式跳过，整理不能擅自关掉待办。
        if(!options.isEmpty() && !json(objects(head.get("candidates_json"))).equals(json(options)))com.ariaplume.es.game.engine.pending.PendingContext.refresh(game,n(head,"id"),options,false,null);
    }
    public String reason(long game,long player,String kind,Map<String,Object> card){
        if("TELESCOPE".equals(kind) && restrictions.forbiddenShopCard(game,player,n(card,"cardId")))return "当前反派不能预留水晶爱心";
        if(Set.of("STAFF_START","TRAILER_START").contains(kind)){
            if(states.equipped(game,player).stream().noneMatch(item->n(item,"id")==n(card,"playerItemId") && n(item,"item_id")==("STAFF_START".equals(kind)?1011:1015)))return "来源装备效果已失效";
            if("TRAILER_START".equals(kind)){
                if(states.realPartners(game,player)>0)return "有伙伴时不能转换";
                int old=states.trailerSpeed(game,player,n(card,"playerItemId")),delta=(int)n(card,"speedDelta");
                if(attributes.calculate(game,player).highest().get("speed")-old+delta<0 || states.capacity(game,player)+old-delta<inventory.itemCount(game,player))return "转换后速度或负重不足";
            }
        }
        if("TELESCOPE".equals(kind) && decks.shopRows(game,null).stream().noneMatch(s->n(s,"id")==n(card,"shelfSlotId") && n(s,"item_card_id")==n(card,"cardId")))return "选定商品已离开公共货架";
        if("QUEST".equals(kind) && !quests.hasCapacity(game,player))return "任务栏已满（上限2张），请先整理或放弃新卡";
        return null;
    }
    public Map<String,Object> display(long game,long player,String kind,Map<String,Object> card){
        var view=new LinkedHashMap<>(card);
        if("STAFF_START".equals(kind))view.put("actionPoints",Math.max(0,attributes.calculate(game,player).highest().get("magic")));
        if("STORYBOOK_TRIGGER".equals(kind)){var values=attributes.calculate(game,player).highest();int reduction=states.glassesReduction(game,player,values.get("charm"));int cloudModifier=clouds.modifier(game,player,7);view.put("attributeValue",values.get("magic"));view.put("baseDifficulty",7);view.put("difficultyReduction",reduction);view.put("cloudDifficultyModifier",cloudModifier);int reviewModifier=checks.reviewDifficultyDelta(game,player);view.put("reviewDifficultyModifier",reviewModifier);view.put("difficulty",7-reduction+cloudModifier+reviewModifier);}
        return view;
    }
    public void resolve(long game,long player,Map<String,Object> head,Map<String,Object> card){
        String kind=s(head,"kind"),reason=reason(game,player,kind,card);if(reason!=null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,reason);
        long source=n(head,"source_id");
        switch(kind){
            case "TELESCOPE"->{
                var shelf=store.one("SELECT * FROM shop_shelf WHERE game_id=? AND id=? AND item_card_id=?",game,n(card,"shelfSlotId"),n(card,"cardId"));var config=store.admitted(game,ResourceKind.ITEM,n(shelf,"item_id"));
                long reservation=store.insert("INSERT INTO player_reserved_shop_item(game_id,player_id,item_id,item_card_id,source_shelf_slot_id,buy_price,status) VALUES(?,?,?,?,?,?,'ACTIVE')",game,player,n(shelf,"item_id"),n(card,"cardId"),n(shelf,"id"),n(config,"buy_price"));
                var bind=new LinkedHashMap<String,Object>();bind.put("shop_shelf_id",null);bind.put("owner_player_id",player);decks.lifecycle().transition(game,DeckKind.ITEM,n(card,"cardId"),"SHELF","RESERVED",bind);
                store.changed("DELETE FROM shop_shelf WHERE game_id=? AND id=?",game,n(shelf,"id"));
                facts.event(game,player,"SHOP_ITEM_RESERVED","RESERVATION",reservation,"ITEM",n(shelf,"item_id"),"SUCCESS",null,null,Map.of("gameItemCardId",n(card,"cardId"),"ownerPlayerId",player,"sourcePlayerItemId",source));
                for(var offer:decks.replenishPublicShop(game))facts.event(game,player,"SHOP_OFFER_REVEALED","SHOP_SHELF",n(offer,"shelfId"),"ITEM",n(offer,"itemId"),"SUCCESS",null,null,offer);
            }
            case "STAFF_START"->{
                long turn=n(store.clock(game,player),"personal_turn_no");states.save(game,player,"STAFF_TURN","TURN:"+turn+":ITEM:"+source,Map.of("playerItemId",source,"enabled",true),turn);
                int magic=Math.max(0,attributes.calculate(game,player).highest().get("magic"));facts.resource(game,player,"SPEED",magic-(int)n(store.player(game,player),"current_speed_points"),"TURN_REFRESH",Map.of("playerItemId",source,"refreshSource","STAFF_TURN_START"));
            }
            case "TRAILER_START"->{int delta=(int)n(card,"speedDelta");states.save(game,player,"TRAILER_CONVERSION","ITEM:"+source,Map.of("playerItemId",source,"speedDelta",delta,"loadDelta",-delta,"state",delta==0?0:1),null);states.validateHoldings(game,player);facts.event(game,player,"TRAILER_CONVERTED","PLAYER_ITEM",source,"ITEM",1015L,"SUCCESS",null,null,card);}
            case "STORYBOOK_TRIGGER"->checks.createStorybook(game,player,source);
            case "QUEST"->quests.acceptReward(game,player,n(card,"questId"),n(card,"cardId"),s(head,"source_type"));
            default->throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED);
        }
    }
    public void lockStorybooks(long game,long player,long quest){
        var original=store.rows("SELECT id FROM game_pending_reward WHERE game_id=? AND player_id=? AND source_type='QUEST_REWARD' AND source_id=? ORDER BY queue_seq,id",game,player,quest).stream().map(r->n(r,"id")).toList();
        for(var book:states.equipped(game,player))if(n(book,"item_id")==1010)states.save(game,player,"STORYBOOK_OPPORTUNITY","QUEST:"+quest+":BOOK:"+n(book,"id"),Map.of("playerQuestId",quest,"playerItemId",n(book,"id"),"originalRewardIds",original,"queued",false),null);
    }
    public void readyStorybooks(long game){
        for(var effect:store.rows("SELECT * FROM game_runtime_effect WHERE game_id=? AND source_code='STORYBOOK_OPPORTUNITY' AND status='ACTIVE' ORDER BY id",game)){
            var data=object(effect.get("payload_json"));if(Boolean.TRUE.equals(data.get("queued")))continue;
            if(((List<?>)data.get("originalRewardIds")).stream().anyMatch(id->store.optional("SELECT id FROM game_pending_reward WHERE game_id=? AND id=? AND status='PENDING'",game,id)!=null))continue;
            data.put("queued",true);store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE id=? AND status='ACTIVE'",json(data),n(effect,"id"));
            rewards.enqueue(game,n(effect,"player_id"),"STORYBOOK_TRIGGER","STORYBOOK",n(effect,"id"),List.of(Map.of("cardId",n(effect,"id"),"playerItemId",n(data,"playerItemId"),"playerQuestId",n(data,"playerQuestId"),"attributeType","MAGIC","difficulty",7,"socialCost",0)));
        }
    }
    public String storybookResult(long game,long player,long source,boolean success){
        if(!success)return "故事书判定失败，本次未获得新任务。";
        var drawn=decks.lifecycle().draw(game,DeckKind.QUEST,1,player,"STORYBOOK");
        var candidates=drawn.stream().map(c->Map.<String,Object>of("cardId",n(c,"id"),"questId",n(c,"quest_id"),"configuration",store.admitted(game,ResourceKind.QUEST,n(c,"quest_id")))).toList();
        long rewardId=rewards.enqueue(game,player,"QUEST","STORYBOOK",source,candidates);
        return rewardId>0?"获得新的任务选择机会，可接受或免费放弃。":"判定成功，但任务牌堆不足。";
    }
}
