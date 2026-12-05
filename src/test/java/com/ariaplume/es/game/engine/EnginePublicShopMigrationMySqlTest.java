package com.ariaplume.es.game.engine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataAccessException;
import static org.junit.jupiter.api.Assertions.*;

// 真实隔离MySQL执行增量和保护回退；保留旧格子货架及全部实卡身份。
@EnabledIfEnvironmentVariable(named="ES_ENGINE_V2_MYSQL_URL",matches=".+")
class EnginePublicShopMigrationMySqlTest {
    final EngineDeckMigrationMySqlTest scripts=new EngineDeckMigrationMySqlTest();
    void rollback(JdbcTemplate jdbc)throws Exception{String sql=scripts.read("db/event_v2_public_shop_rollback.sql");jdbc.execute(sql.substring(sql.indexOf("CREATE PROCEDURE"),sql.indexOf("END$$")+3));try{jdbc.execute("CALL rollback_empty_public_shop()");}finally{jdbc.execute("DROP PROCEDURE rollback_empty_public_shop");}}
    @Test void actualMigrationPreservesLegacyRowsAndSupportsPublicSlotUniqueness()throws Exception{
        var jdbc=new JdbcTemplate(EngineTestDatabase.create());scripts.oldPlayer(jdbc);long game=jdbc.queryForObject("SELECT id FROM game_session",Long.class);long card=card(jdbc,game,1003),other=card(jdbc,game,1005);
        jdbc.update("INSERT INTO shop_shelf(game_id,cell_id,slot_no,item_id,item_card_id) VALUES(?,90000102,1,1003,?)",game,card);long legacy=jdbc.queryForObject("SELECT id FROM shop_shelf WHERE game_id=?",Long.class,game);jdbc.update("UPDATE game_item_card SET shop_shelf_id=? WHERE id=?",legacy,card);rollback(jdbc);scripts.execute(jdbc,"db/event_v2_public_shop_preflight.sql");scripts.execute(jdbc,"db/event_v2_public_shop.sql");assertEquals(90000102,jdbc.queryForObject("SELECT cell_id FROM shop_shelf WHERE game_id=?",Long.class,game));assertEquals(legacy,jdbc.queryForObject("SELECT shop_shelf_id FROM game_item_card WHERE id=?",Long.class,card));
        jdbc.update("INSERT INTO shop_shelf(game_id,cell_id,slot_no,item_id,item_card_id) VALUES(?,NULL,1,1005,?)",game,other);assertThrows(DataAccessException.class,()->jdbc.update("INSERT INTO shop_shelf(game_id,cell_id,slot_no,item_id,item_card_id) VALUES(?,NULL,1,1003,?)",game,card));assertThrows(DataAccessException.class,()->jdbc.update("INSERT INTO shop_shelf(game_id,cell_id,slot_no,item_id,item_card_id) VALUES(?,NULL,2,1005,?)",game,other));assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM shop_shelf WHERE game_id=?",Integer.class,game));long secondPlayer=scripts.oldPlayer(jdbc);long secondGame=jdbc.queryForObject("SELECT game_id FROM game_player WHERE id=?",Long.class,secondPlayer);assertThrows(DataAccessException.class,()->jdbc.update("INSERT INTO shop_shelf(game_id,cell_id,slot_no,item_id,item_card_id) VALUES(?,NULL,1,1005,?)",secondGame,other));assertThrows(DataAccessException.class,()->rollback(jdbc));
    }
    @Test void invalidPublicSlotOrMissingPhysicalIdentityIsRejected()throws Exception{var jdbc=new JdbcTemplate(EngineTestDatabase.create());scripts.oldPlayer(jdbc);long game=jdbc.queryForObject("SELECT id FROM game_session",Long.class),card=card(jdbc,game,1003);assertThrows(DataAccessException.class,()->jdbc.update("INSERT INTO shop_shelf(game_id,cell_id,slot_no,item_id,item_card_id) VALUES(?,NULL,4,1003,?)",game,card));assertThrows(DataAccessException.class,()->jdbc.update("INSERT INTO shop_shelf(game_id,cell_id,slot_no,item_id) VALUES(?,NULL,1,1003)",game));}
    @Test void rollbackRefusesNewBatchEvenWithEmptyShelf()throws Exception{var jdbc=new JdbcTemplate(EngineTestDatabase.create());scripts.oldPlayer(jdbc);jdbc.update("UPDATE game_engine_state SET batch_id=?",EngineAdmission.BATCH);assertThrows(DataAccessException.class,()->rollback(jdbc));assertEquals(1,scripts.column(jdbc,"shop_shelf","public_slot_no"));}
    @Test void emptyRollbackReapplyKeepsTemplatesAndOldCellIndexes()throws Exception{var jdbc=new JdbcTemplate(EngineTestDatabase.create());long before=jdbc.queryForObject("SELECT COUNT(*) FROM item_config",Long.class);rollback(jdbc);assertEquals(0,scripts.column(jdbc,"shop_shelf","public_slot_no"));scripts.execute(jdbc,"db/event_v2_public_shop.sql");assertEquals(before,jdbc.queryForObject("SELECT COUNT(*) FROM item_config",Long.class));assertEquals(1,scripts.column(jdbc,"shop_shelf","public_slot_no"));}
    long card(JdbcTemplate jdbc,long game,long item){jdbc.update("INSERT INTO game_item_card(game_id,item_id,card_status) VALUES(?,?,'SHELF')",game,item);return jdbc.queryForObject("SELECT MAX(id) FROM game_item_card WHERE game_id=?",Long.class,game);}
}
