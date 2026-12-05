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
    private final EngineCardLifecycle lifecycle;
    public EngineDecks(EngineStore store,EngineFacts facts){this.store=store;this.facts=facts;this.lifecycle=new EngineCardLifecycle(store,facts);}
    public EngineCardLifecycle lifecycle(){return lifecycle;}
    public boolean unified(long game){return lifecycle.enabled(game);}
    public boolean publicShop(long game){return EngineAdmission.publicShop(store.state(game));}

    public void requirePublicShopSchema(){
        try{store.rows("SELECT public_slot_no FROM shop_shelf WHERE 1=0");
            store.jdbc().execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection->{
                boolean nullable=false;try(var c=connection.getMetaData().getColumns(connection.getCatalog(),null,"shop_shelf","cell_id")){while(c.next())nullable=c.getInt("NULLABLE")==java.sql.DatabaseMetaData.columnNullable;}
                var indexes=new HashMap<String,TreeMap<Short,String>>();try(var rows=connection.getMetaData().getIndexInfo(connection.getCatalog(),null,"shop_shelf",true,false)){while(rows.next()){String column=rows.getString("COLUMN_NAME");if(column!=null)indexes.computeIfAbsent(rows.getString("INDEX_NAME"),ignored->new TreeMap<>()).put(rows.getShort("ORDINAL_POSITION"),column.toLowerCase(Locale.ROOT));}}
                var values=indexes.values().stream().map(i->List.copyOf(i.values())).toList();
                boolean check=false;try(var statement=connection.prepareStatement("SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema=? AND LOWER(table_name)='shop_shelf' AND LOWER(constraint_name)='ck_public_shop_slot' AND constraint_type='CHECK'")){statement.setString(1,"H2".equals(connection.getMetaData().getDatabaseProductName())?connection.getSchema():connection.getCatalog());try(var result=statement.executeQuery()){result.next();check=result.getInt(1)==1;}}
                if(!nullable || !check || !values.contains(List.of("game_id","public_slot_no")) || !values.contains(List.of("item_card_id")))throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.GAME_ENGINE_SCHEMA_REQUIRED,"公共货架须具备可空地点、公共槽位唯一、实卡唯一及有效槽位约束");return null;
            });
        }catch(org.springframework.jdbc.BadSqlGrammarException missing){throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.GAME_ENGINE_SCHEMA_REQUIRED,"公共商店结构未就绪，请核对增量迁移");}
    }
    // 地点仅用于旧批次库存；新批次不能隐藏或接受按格子写入的旁路货架。
    public List<Map<String,Object>> shopRows(long game,Long cell){
        if(!publicShop(game))return store.rows("SELECT * FROM shop_shelf WHERE game_id=? AND cell_id=? ORDER BY slot_no",game,cell);
        var rows=store.rows("SELECT * FROM shop_shelf WHERE game_id=? ORDER BY slot_no",game);
        var slots=new HashSet<Long>();var cards=new HashSet<Long>();
        for(var row:rows)if(row.get("cell_id")!=null || n(row,"slot_no")<1 || n(row,"slot_no")>3 || row.get("item_card_id")==null || !slots.add(n(row,"slot_no")) || !cards.add(n(row,"item_card_id")))throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.GAME_SNAPSHOT_MISSING,"公共货架混入非公共或损坏槽位");
        var physical=new HashMap<Long,Map<String,Object>>();store.rows("SELECT * FROM game_item_card WHERE game_id=? AND card_status='SHELF'",game).forEach(card->physical.put(n(card,"id"),card));
        if(physical.size()!=rows.size())throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.GAME_SNAPSHOT_MISSING,"公共货架与实卡数量不一致");
        for(var row:rows){var card=physical.get(n(row,"item_card_id"));if(card==null || card.get("shop_shelf_id")==null || n(card,"shop_shelf_id")!=n(row,"id") || n(card,"item_id")!=n(row,"item_id") || card.get("owner_player_id")!=null || card.get("player_item_id")!=null)throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.GAME_SNAPSHOT_MISSING,"公共货架实卡绑定损坏");}
        return rows;
    }

    public void initialize(long gameId) {
        if(unified(gameId)){
            lifecycle.initialize(gameId);
            for(var cell:store.configs(gameId,ResourceKind.CELL,true)){
                store.changed("INSERT INTO game_cell_runtime(game_id,cell_id,investigation_available) VALUES(?,?,1)",gameId,n(cell,"id"));
                if(!publicShop(gameId) && tag(cell,"SHOP"))replenishShop(gameId,n(cell,"id"));
            }
            if(publicShop(gameId))replenishPublicShop(gameId);
            replenishQuests(gameId);return;
        }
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
        if(unified(gameId))return lifecycle.draw(gameId,DeckKind.ITEM,count,lifecycle.actor(gameId),"ITEM_DRAW");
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
        if(publicShop(gameId))return replenishPublicShop(gameId);
        var revealed=new ArrayList<Map<String,Object>>();
        var occupied=new HashSet<Long>();store.rows("SELECT slot_no FROM shop_shelf WHERE game_id=? AND cell_id=?",gameId,cellId).forEach(r->occupied.add(n(r,"slot_no")));
        if(unified(gameId)){
            if(occupied.size()==3)return revealed;
            var cards=lifecycle.draw(gameId,DeckKind.ITEM,3-occupied.size(),lifecycle.actor(gameId),"SHOP_REPLENISH");int index=0;
            for(int slot=1;slot<=3 && index<cards.size();slot++)if(!occupied.contains((long)slot)){
                var card=cards.get(index++);long shelf=store.insert("INSERT INTO shop_shelf(game_id,cell_id,slot_no,item_id,item_card_id) VALUES(?,?,?,?,?)",gameId,cellId,slot,n(card,"item_id"),n(card,"id"));
                var publicShelf=new LinkedHashMap<String,Object>();publicShelf.put("shop_shelf_id",shelf);publicShelf.put("owner_player_id",null);lifecycle.transition(gameId,DeckKind.ITEM,n(card,"id"),"PENDING","SHELF",publicShelf);
                revealed.add(Map.of("shelfId",shelf,"gameItemCardId",n(card,"id"),"itemId",n(card,"item_id"),"slotNo",slot,"cellId",cellId));
            }return revealed;
        }
        for(int slot=1;slot<=3;slot++) if(!occupied.contains((long)slot)) {
            var cards=drawItems(gameId,1);if(cards.isEmpty())break;var card=cards.get(0);
            long shelf=store.insert("INSERT INTO shop_shelf(game_id,cell_id,slot_no,item_id,item_card_id) VALUES(?,?,?,?,?)",gameId,cellId,slot,n(card,"item_id"),n(card,"id"));
            store.changed("UPDATE game_item_card SET card_status='SHELF',shop_shelf_id=? WHERE id=? AND game_id=? AND card_status='PENDING'",shelf,n(card,"id"),gameId);
            revealed.add(Map.of("shelfId",shelf,"gameItemCardId",n(card,"id"),"itemId",n(card,"item_id"),"slotNo",slot,"cellId",cellId));
        }
        return revealed;
    }
    public List<Map<String,Object>> replenishPublicShop(long game){
        if(!publicShop(game))throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.GAME_ENGINE_INCOMPATIBLE);
        var occupied=new HashSet<Long>();shopRows(game,null).forEach(row->occupied.add(n(row,"slot_no")));
        var revealed=new ArrayList<Map<String,Object>>();if(occupied.size()==3)return revealed;
        var cards=lifecycle.draw(game,DeckKind.ITEM,3-occupied.size(),lifecycle.actor(game),"SHOP_REPLENISH");int index=0;
        for(int slot=1;slot<=3 && index<cards.size();slot++)if(!occupied.contains((long)slot)){
            var card=cards.get(index++);long shelf=store.insert("INSERT INTO shop_shelf(game_id,cell_id,slot_no,item_id,item_card_id) VALUES(?,NULL,?,?,?)",game,slot,n(card,"item_id"),n(card,"id"));
            var binding=new LinkedHashMap<String,Object>();binding.put("shop_shelf_id",shelf);binding.put("owner_player_id",null);lifecycle.transition(game,DeckKind.ITEM,n(card,"id"),"PENDING","SHELF",binding);
            revealed.add(Map.of("shelfId",shelf,"gameItemCardId",n(card,"id"),"itemId",n(card,"item_id"),"slotNo",slot,"inventoryScope","GAME","inventoryGameId",game));
        }return revealed;
    }
    public List<Map<String,Object>> replenishQuests(long gameId) {
        var revealed=new ArrayList<Map<String,Object>>();
        var occupied=new HashSet<Long>();store.rows("SELECT slot_no FROM player_quest_offer WHERE game_id=? AND player_id=0",gameId).forEach(r->occupied.add(n(r,"slot_no")));
        if(unified(gameId)){
            if(occupied.size()==3)return revealed;
            var cards=lifecycle.draw(gameId,DeckKind.QUEST,3-occupied.size(),lifecycle.actor(gameId),"QUEST_BOARD_REPLENISH");int index=0;
            for(int slot=1;slot<=3 && index<cards.size();slot++)if(!occupied.contains((long)slot)){
                var card=cards.get(index++);long quest=n(card,"quest_id");var publicOwner=new LinkedHashMap<String,Object>();publicOwner.put("owner_player_id",null);lifecycle.transition(gameId,DeckKind.QUEST,n(card,"id"),"PENDING","OFFER",publicOwner);
                long offer=store.insert("INSERT INTO player_quest_offer(game_id,player_id,quest_id,slot_no) VALUES(?,0,?,?)",gameId,quest,slot);
                revealed.add(Map.of("offerId",offer,"questId",quest,"slotNo",slot,"publicBoard",true,"gameQuestCardId",n(card,"id")));
            }return revealed;
        }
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
        if(unified(gameId))return lifecycle.draw(gameId,DeckKind.PARTNER,count,lifecycle.actor(gameId),"PARTNER_RECRUIT");
        var cards=new ArrayList<>(store.rows("SELECT * FROM game_partner_card WHERE game_id=? AND card_status='DECK' ORDER BY id",gameId));
        Collections.shuffle(cards,random);
        return cards.subList(0,Math.min(count,cards.size())).stream().map(c->{store.admitted(gameId,ResourceKind.PARTNER,n(c,"partner_id"));return c;}).toList();
    }
}
