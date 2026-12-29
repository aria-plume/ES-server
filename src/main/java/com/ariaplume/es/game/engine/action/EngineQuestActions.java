package com.ariaplume.es.game.engine.action;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.review.contracts.ContractQuests;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineQuestActions {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private ContractQuests contracts;
    private final EngineStore store;private final EngineFacts facts;private final EngineQuests quests;
    private final EngineItemActions items;private final EngineDecks decks;
    public EngineQuestActions(EngineStore store,EngineFacts facts,EngineQuests quests,EngineItemActions items,EngineDecks decks){this.store=store;this.facts=facts;this.quests=quests;this.items=items;this.decks=decks;}
    public void submit(long gameId,long playerId,long questId,long itemInstance) {
        var instance=quests.active(gameId,playerId,questId);quests.validateLocation(gameId,playerId,instance);
        var config=store.admitted(gameId,ResourceKind.QUEST,questId);
        if(!"SUBMIT_ITEM".equals(s(config,"trigger_type")))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE);
        var owned=items.owned(gameId,playerId,itemInstance);var item=store.admitted(gameId,ResourceKind.ITEM,n(owned,"item_id"));
        if(!"HAND".equals(s(owned,"location")))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"已装备道具不可直接交付，请先合法卸装");
        if(config.get("required_item_id")!=null && n(config,"required_item_id")!=n(item,"id"))throw new BusinessException(ErrorCode.PARAM_INVALID,"提交物品不符合任务");
        String category=com.ariaplume.es.game.engine.skill.CharacterSkillHandler.category(store,gameId,playerId,owned);
        if(config.get("required_item_category")!=null && !Objects.equals(s(config,"required_item_category"),category))throw new BusinessException(ErrorCode.PARAM_INVALID,"提交物品类别不符合任务");
        if(EngineOrdinaryQuestRules.supports(config) && (owned.get("item_card_id")==null || store.rows("SELECT id FROM game_item_card WHERE id=? AND game_id=? AND owner_player_id=? AND player_item_id=? AND item_id=? AND card_status=?",owned.get("item_card_id"),gameId,playerId,itemInstance,n(item,"id"),s(owned,"location")).size()!=1))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"提交道具缺少一致的真实实卡归属");
        items.change(gameId,playerId,owned,"DISCARD","ITEM_DISCARDED");
        var submitted=new LinkedHashMap<String,Object>();submitted.put("playerQuestId",n(instance,"id"));submitted.put("questId",questId);submitted.put("questCode",s(config,"quest_code"));submitted.put("source","QUEST_SUBMIT");submitted.put("itemCategory",category);submitted.put("playerItemId",itemInstance);submitted.put("gameItemCardId",owned.get("item_card_id"));
        facts.event(gameId,playerId,"QUEST_ITEM_SUBMITTED","PLAYER_QUEST",n(instance,"id"),"ITEM",n(item,"id"),"SUCCESS","ITEM",-1,
                submitted);
    }
    public void pay(long gameId,long playerId,long questId) {
        var instance=quests.active(gameId,playerId,questId);quests.validateLocation(gameId,playerId,instance);
        var config=store.admitted(gameId,ResourceKind.QUEST,questId);
        contracts.validatePayment(gameId,playerId,instance,config);
        if(!"PAY_RESOURCE".equals(s(config,"trigger_type")))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE);
        var meta=Map.<String,Object>of("playerQuestId",n(instance,"id"),"questId",questId,"source","QUEST_PAYMENT","questCode",s(config,"quest_code"));
        facts.resource(gameId,playerId,"COINS",-(int)n(config,"required_coin_cost"),"QUEST_PAYMENT",meta);
        facts.resource(gameId,playerId,"PRESTIGE",-(int)n(config,"required_prestige_cost"),"QUEST_PAYMENT",meta);
        facts.resource(gameId,playerId,"SOCIAL",-(int)n(config,"required_social_cost"),"QUEST_PAYMENT",meta);
        facts.event(gameId,playerId,"QUEST_RESOURCE_PAID","PLAYER_QUEST",n(instance,"id"),"QUEST",questId,"SUCCESS",null,null,meta);
    }
    public void refresh(long gameId,long playerId) {
        var cell=store.config(gameId,ResourceKind.CELL,n(store.player(gameId,playerId),"current_cell_id"));
        if(!tag(cell,"CITY_HALL") && !tag(cell,"QUEST_BOARD") && !tag(cell,"START"))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE);
        facts.resource(gameId,playerId,"SOCIAL",-1,"QUEST_REFRESH",Map.of());
        for(var offer:store.rows("SELECT * FROM player_quest_offer WHERE game_id=? AND player_id=0 ORDER BY slot_no",gameId)) {
            store.changed("DELETE FROM player_quest_offer WHERE id=? AND game_id=?",n(offer,"id"),gameId);
            decks.lifecycle().discard(gameId,DeckKind.QUEST,n(store.one("SELECT id FROM game_quest_deck WHERE game_id=? AND quest_id=?",gameId,n(offer,"quest_id")),"id"),"OFFER",playerId,"REFRESHED",Map.of("offerId",n(offer,"id")));
            facts.event(gameId,playerId,"QUEST_OFFER_DISCARDED","QUEST_OFFER",n(offer,"id"),"QUEST",n(offer,"quest_id"),"SUCCESS","CARD_STATUS",null,Map.of("slotNo",n(offer,"slot_no")));
        }
        for(var candidate:decks.replenishQuests(gameId))facts.event(gameId,playerId,"QUEST_OFFER_REVEALED","QUEST_OFFER",n(candidate,"offerId"),"QUEST",n(candidate,"questId"),"SUCCESS","CARD_STATUS",null,candidate);
    }
}
