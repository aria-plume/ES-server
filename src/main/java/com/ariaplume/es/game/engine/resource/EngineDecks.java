package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.game.engine.*;
import org.springframework.stereotype.Service;
import java.security.SecureRandom;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineDecks {
    private final EngineStore store;
    private final EngineFacts facts;
    private final SecureRandom random=new SecureRandom();
    public EngineDecks(EngineStore store,EngineFacts facts){this.store=store;this.facts=facts;}

    public void initialize(long gameId) {
        for(var config:store.configs(gameId,ResourceKind.ITEM,true))
            for(int i=0;i<n(config,"deck_copy_count");i++) store.insert("INSERT INTO game_item_card(game_id,item_id,card_status) VALUES(?,?,'DECK')",gameId,n(config,"id"));
        for(var config:store.configs(gameId,ResourceKind.PARTNER,true))
            store.insert("INSERT INTO game_partner_card(game_id,partner_id,card_status) VALUES(?,?,'DECK')",gameId,n(config,"id"));
        var quests=new ArrayList<>(store.configs(gameId,ResourceKind.QUEST,true));Collections.shuffle(quests,random);
        for(int i=0;i<quests.size();i++) store.insert("INSERT INTO game_quest_deck(game_id,quest_id,deck_position,status) VALUES(?,?,?,'DECK')",gameId,n(quests.get(i),"id"),i);
        for(var config:store.configs(gameId,ResourceKind.TREASURE,true))
            store.insert("INSERT INTO game_investigation_card(game_id,investigation_card_id,card_status) VALUES(?,?,'DECK')",gameId,n(config,"id"));
        for(var cell:store.configs(gameId,ResourceKind.CELL,true)) {
            store.changed("INSERT INTO game_cell_runtime(game_id,cell_id,investigation_available) VALUES(?,?,1)",gameId,n(cell,"id"));
            if(tag(cell,"SHOP")) replenishShop(gameId,n(cell,"id"));
        }
        replenishQuests(gameId);
    }

    public List<Map<String,Object>> drawItems(long gameId,int count) {
        var result=new ArrayList<Map<String,Object>>();
        for(int i=0;i<count;i++) {
            var deck=store.rows("SELECT * FROM game_item_card WHERE game_id=? AND card_status='DECK' ORDER BY id",gameId);
            if(deck.isEmpty()) {
                store.jdbc().update("UPDATE game_item_card SET card_status='DECK',owner_player_id=NULL,player_item_id=NULL,shop_shelf_id=NULL,discard_reason=NULL WHERE game_id=? AND card_status='DISCARD'",gameId);
                deck=store.rows("SELECT * FROM game_item_card WHERE game_id=? AND card_status='DECK' ORDER BY id",gameId);
            }
            if(deck.isEmpty())break;
            var card=deck.get(random.nextInt(deck.size()));store.admitted(gameId,ResourceKind.ITEM,n(card,"item_id"));
            store.changed("UPDATE game_item_card SET card_status='PENDING' WHERE game_id=? AND id=? AND card_status='DECK'",gameId,n(card,"id"));
            result.add(card);
        }
        return result;
    }

    public List<Map<String,Object>> replenishShop(long gameId,long cellId) {
        var revealed=new ArrayList<Map<String,Object>>();
        var occupied=new HashSet<Long>();store.rows("SELECT slot_no FROM shop_shelf WHERE game_id=? AND cell_id=?",gameId,cellId).forEach(r->occupied.add(n(r,"slot_no")));
        for(int slot=1;slot<=3;slot++) if(!occupied.contains((long)slot)) {
            var cards=drawItems(gameId,1);if(cards.isEmpty())break;var card=cards.get(0);
            long shelf=store.insert("INSERT INTO shop_shelf(game_id,cell_id,slot_no,item_id,item_card_id) VALUES(?,?,?,?,?)",gameId,cellId,slot,n(card,"item_id"),n(card,"id"));
            store.changed("UPDATE game_item_card SET card_status='SHELF',shop_shelf_id=? WHERE id=? AND game_id=? AND card_status='PENDING'",shelf,n(card,"id"),gameId);
            revealed.add(Map.of("shelfId",shelf,"gameItemCardId",n(card,"id"),"itemId",n(card,"item_id"),"slotNo",slot,"cellId",cellId));
        }
        return revealed;
    }
    public List<Map<String,Object>> replenishQuests(long gameId) {
        var revealed=new ArrayList<Map<String,Object>>();
        var occupied=new HashSet<Long>();store.rows("SELECT slot_no FROM player_quest_offer WHERE game_id=? AND player_id=0",gameId).forEach(r->occupied.add(n(r,"slot_no")));
        for(int slot=1;slot<=3;slot++) if(!occupied.contains((long)slot)) {
            var card=store.optional("SELECT * FROM game_quest_deck WHERE game_id=? AND status='DECK' ORDER BY deck_position,id LIMIT 1",gameId);
            if(card==null)break;store.admitted(gameId,ResourceKind.QUEST,n(card,"quest_id"));
            store.changed("UPDATE game_quest_deck SET status='OFFER' WHERE id=? AND status='DECK'",n(card,"id"));
            long offer=store.insert("INSERT INTO player_quest_offer(game_id,player_id,quest_id,slot_no) VALUES(?,0,?,?)",gameId,n(card,"quest_id"),slot);
            revealed.add(Map.of("offerId",offer,"questId",n(card,"quest_id"),"slotNo",slot,"publicBoard",true));
        }
        return revealed;
    }
    public List<Map<String,Object>> drawPartners(long gameId,int count) {
        var cards=new ArrayList<>(store.rows("SELECT * FROM game_partner_card WHERE game_id=? AND card_status='DECK' ORDER BY id",gameId));
        Collections.shuffle(cards,random);
        return cards.subList(0,Math.min(count,cards.size())).stream().map(c->{store.admitted(gameId,ResourceKind.PARTNER,n(c,"partner_id"));return c;}).toList();
    }
}
