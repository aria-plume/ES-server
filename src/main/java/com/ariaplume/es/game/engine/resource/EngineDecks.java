package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.game.engine.*;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineDecks {
    private final EngineStore store;
    private final EngineCardLifecycle lifecycle;
    public EngineDecks(EngineStore store,EngineFacts facts){this.store=store;this.lifecycle=new EngineCardLifecycle(store,facts);}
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
    // 所有商店入口访问同一公共货架，地点只用于调用方的购物资格。
    public List<Map<String,Object>> shopRows(long game,Long cell){
        publicShop(game);
        var rows=store.rows("SELECT * FROM shop_shelf WHERE game_id=? ORDER BY slot_no",game);
        var slots=new HashSet<Long>();var cards=new HashSet<Long>();
        for(var row:rows)if(row.get("cell_id")!=null || n(row,"slot_no")<1 || n(row,"slot_no")>3 || row.get("item_card_id")==null || !slots.add(n(row,"slot_no")) || !cards.add(n(row,"item_card_id")))throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.GAME_SNAPSHOT_MISSING,"公共货架混入非公共或损坏槽位");
        var physical=new HashMap<Long,Map<String,Object>>();store.rows("SELECT * FROM game_item_card WHERE game_id=? AND card_status='SHELF'",game).forEach(card->physical.put(n(card,"id"),card));
        if(physical.size()!=rows.size())throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.GAME_SNAPSHOT_MISSING,"公共货架与实卡数量不一致");
        for(var row:rows){var card=physical.get(n(row,"item_card_id"));if(card==null || card.get("shop_shelf_id")==null || n(card,"shop_shelf_id")!=n(row,"id") || n(card,"item_id")!=n(row,"item_id") || card.get("owner_player_id")!=null || card.get("player_item_id")!=null)throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.GAME_SNAPSHOT_MISSING,"公共货架实卡绑定损坏");}
        return rows;
    }
    public void initialize(long gameId) {
        unified(gameId);publicShop(gameId);
        lifecycle.initialize(gameId);
        for(var cell:store.configs(gameId,ResourceKind.CELL,true))
            store.changed("INSERT INTO game_cell_runtime(game_id,cell_id,investigation_available) VALUES(?,?,1)",gameId,n(cell,"id"));
        replenishPublicShop(gameId);
        replenishQuests(gameId);
    }
    public List<Map<String,Object>> drawItems(long game,int count) {
        return lifecycle.draw(game,DeckKind.ITEM,count,lifecycle.actor(game),"ITEM_DRAW");
    }
    public List<Map<String,Object>> replenishShop(long game,long ignoredCell) {return replenishPublicShop(game);}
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
        unified(gameId);
        var revealed=new ArrayList<Map<String,Object>>();
        var occupied=new HashSet<Long>();store.rows("SELECT slot_no FROM player_quest_offer WHERE game_id=? AND player_id=0",gameId).forEach(r->occupied.add(n(r,"slot_no")));

            if(occupied.size()==3)return revealed;
            var cards=lifecycle.draw(gameId,DeckKind.QUEST,3-occupied.size(),lifecycle.actor(gameId),"QUEST_BOARD_REPLENISH");int index=0;
            for(int slot=1;slot<=3 && index<cards.size();slot++)if(!occupied.contains((long)slot)){
                var card=cards.get(index++);long quest=n(card,"quest_id");var publicOwner=new LinkedHashMap<String,Object>();publicOwner.put("owner_player_id",null);lifecycle.transition(gameId,DeckKind.QUEST,n(card,"id"),"PENDING","OFFER",publicOwner);
                long offer=store.insert("INSERT INTO player_quest_offer(game_id,player_id,quest_id,slot_no) VALUES(?,0,?,?)",gameId,quest,slot);
                revealed.add(Map.of("offerId",offer,"questId",quest,"slotNo",slot,"publicBoard",true,"gameQuestCardId",n(card,"id")));
            }return revealed;
    }
    public List<Map<String,Object>> drawPartners(long game,int count) {
        return lifecycle.draw(game,DeckKind.PARTNER,count,lifecycle.actor(game),"PARTNER_RECRUIT");
    }
}
