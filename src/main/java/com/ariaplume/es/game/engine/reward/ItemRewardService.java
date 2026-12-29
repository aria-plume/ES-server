package com.ariaplume.es.game.engine.reward;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

import com.ariaplume.es.game.engine.pending.PendingQueue;
@Service
public class ItemRewardService {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineDecks decks;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineStore store;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineFacts facts;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private PendingQueue queue;

    public long frozenChoices(long gameId,long playerId,int claims,int count,String source,Long sourceId,RewardPlan plan){
        long first=0;for(int i=0;i<claims;i++){long reward=frozenChoice(gameId,playerId,count,source,sourceId,plan);if(first==0)first=reward;}return first;
    }
    private long frozenChoice(long gameId,long playerId,int count,String source,Long sourceId,RewardPlan plan){
        var cards=decks.lifecycle().draw(gameId,DeckKind.ITEM,count,playerId,source);var candidates=new ArrayList<Map<String,Object>>();
        for(var card:cards) {
            candidates.add(Map.of("cardId",n(card,"id"),"itemId",n(card,"item_id")));
            store.changed("UPDATE game_item_card SET owner_player_id=? WHERE id=? AND game_id=? AND card_status='PENDING'",playerId,n(card,"id"),gameId);
            var data=new LinkedHashMap<String,Object>(Map.of("source",source,"fromStatus","DECK","toStatus","PENDING"));if(plan!=null)data.put("rewardPlan",plan);facts.event(gameId,playerId,"ITEM_REWARD_PENDING","ITEM_CARD",n(card,"id"),"ITEM",n(card,"item_id"),"SUCCESS","CARD_STATUS",null,data);
        }
        return queue.enqueue(gameId,playerId,"ITEM",source,sourceId,candidates);
    }

    public void frozenItemGrants(long game,long player,int count,String source,long sourceId,RewardPlan plan){
        var cards=decks.lifecycle().draw(game,DeckKind.ITEM,count,player,source);
        for(var card:cards){store.changed("UPDATE game_item_card SET owner_player_id=? WHERE id=? AND game_id=? AND card_status='PENDING'",player,n(card,"id"),game);var data=new LinkedHashMap<String,Object>();data.put("source",source);if(plan!=null)data.put("rewardPlan",plan);facts.event(game,player,"ITEM_REWARD_PENDING","ITEM_CARD",n(card,"id"),"ITEM",n(card,"item_id"),"SUCCESS","CARD_STATUS",null,data);queue.enqueue(game,player,"ITEM",source,sourceId,List.of(Map.of("cardId",n(card,"id"),"itemId",n(card,"item_id"))));}
    }






}
