package com.ariaplume.es.game.engine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

// 真实MySQL/InnoDB的DDL、生成列与保护回退，不用H2结果替代迁移证据。
@EnabledIfEnvironmentVariable(named="ES_ENGINE_V2_MYSQL_URL",matches=".+")
class EngineDeckMigrationMySqlTest {
    @Test void migrationPreservesOldHistoryAndAllowsOnlyDistinctActiveInstances()throws Exception{
        var jdbc=new JdbcTemplate(EngineTestDatabase.create());long player=oldPlayer(jdbc),game=jdbc.queryForObject("SELECT game_id FROM game_player WHERE id=?",Long.class,player),quest=jdbc.queryForObject("SELECT id FROM quest_config WHERE quest_code='OFFICIAL_QUEST_038'",Long.class);
        jdbc.update("INSERT INTO player_quest(game_id,player_id,quest_id,progress,status) VALUES(?,?,?,3,'COMPLETED')",game,player,quest);
        jdbc.update("INSERT INTO game_quest_discard(game_id,quest_id,reason) VALUES(?,?,'COMPLETED')",game,quest);
        long templates=jdbc.queryForObject("SELECT COUNT(*) FROM quest_config",Long.class);rollback(jdbc);assertEquals(0,column(jdbc,"game_item_card","deck_position"));
        execute(jdbc,"db/event_v2_deck_lifecycle_preflight.sql");execute(jdbc,"db/event_v2_deck_lifecycle.sql");
        assertEquals(3,jdbc.queryForObject("SELECT progress FROM player_quest WHERE game_id=?",Integer.class,game));assertEquals(templates,jdbc.queryForObject("SELECT COUNT(*) FROM quest_config",Long.class));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM game_quest_discard WHERE game_id=?",Integer.class,game));
        jdbc.update("INSERT INTO player_quest(game_id,player_id,quest_id,progress,status) VALUES(?,?,?,3,'COMPLETED')",game,player,quest);jdbc.update("INSERT INTO player_quest(game_id,player_id,quest_id,progress,status) VALUES(?,?,?,0,'IN_PROGRESS')",game,player,quest);
        assertThrows(DataAccessException.class,()->jdbc.update("INSERT INTO player_quest(game_id,player_id,quest_id,progress,status) VALUES(?,?,?,0,'READY_TO_SETTLE')",game,player,quest));assertEquals(3,jdbc.queryForObject("SELECT COUNT(*) FROM player_quest WHERE game_id=?",Integer.class,game));
        long partner=jdbc.queryForObject("SELECT id FROM partner_config WHERE partner_code='BIG_MAC'",Long.class);for(int i=0;i<2;i++)jdbc.update("INSERT INTO player_partner(game_id,player_id,partner_id,status) VALUES(?,?,?,'DISMISSED')",game,player,partner);jdbc.update("INSERT INTO player_partner(game_id,player_id,partner_id,status) VALUES(?,?,?,'ACTIVE')",game,player,partner);assertThrows(DataAccessException.class,()->jdbc.update("INSERT INTO player_partner(game_id,player_id,partner_id,status) VALUES(?,?,?,'PENDING_ACTIVE')",game,player,partner));
        jdbc.update("INSERT INTO game_quest_discard(game_id,quest_id,reason) VALUES(?,?,'COMPLETED')",game,quest);assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM game_quest_discard WHERE game_id=?",Integer.class,game));assertThrows(DataAccessException.class,()->rollback(jdbc));
    }
    @Test void rollbackRejectsNewBatchBeforeAnyCardWasDrawn()throws Exception{var jdbc=new JdbcTemplate(EngineTestDatabase.create());oldPlayer(jdbc);jdbc.update("UPDATE game_engine_state SET batch_id=?",EngineAdmission.BATCH);assertThrows(DataAccessException.class,()->rollback(jdbc));assertEquals(1,column(jdbc,"game_item_card","deck_position"));}
    @Test void uniqueDeckPositionsAndNullNonDeckPositionsAreEnforced()throws Exception{var jdbc=new JdbcTemplate(EngineTestDatabase.create());oldPlayer(jdbc);long game=jdbc.queryForObject("SELECT id FROM game_session",Long.class);jdbc.update("INSERT INTO game_item_card(game_id,item_id,card_status,deck_position) VALUES(?,1003,'DECK',0)",game);assertThrows(DataAccessException.class,()->jdbc.update("INSERT INTO game_item_card(game_id,item_id,card_status,deck_position) VALUES(?,1005,'DECK',0)",game));jdbc.update("INSERT INTO game_item_card(game_id,item_id,card_status) VALUES(?,1005,'PENDING')",game);jdbc.update("INSERT INTO game_item_card(game_id,item_id,card_status) VALUES(?,1017,'HAND')",game);assertThrows(DataAccessException.class,()->rollback(jdbc));}
    @Test void emptyRollbackAndReapplyDoNotChangeConfiguration()throws Exception{var jdbc=new JdbcTemplate(EngineTestDatabase.create());long items=jdbc.queryForObject("SELECT COUNT(*) FROM item_config",Long.class);rollback(jdbc);assertEquals(0,column(jdbc,"player_quest","active_quest_id"));execute(jdbc,"db/event_v2_deck_lifecycle.sql");assertEquals(items,jdbc.queryForObject("SELECT COUNT(*) FROM item_config",Long.class));assertEquals(1,column(jdbc,"player_quest","active_quest_id"));}
    long oldPlayer(JdbcTemplate jdbc){jdbc.update("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,'unused','牌堆迁移隔离')","deckmigration_"+UUID.randomUUID());long user=jdbc.queryForObject("SELECT MAX(id) FROM app_user",Long.class);jdbc.update("INSERT INTO game_session(map_config_id,status,current_turn_user_id) VALUES(900001,'RUNNING',?)",user);long game=jdbc.queryForObject("SELECT MAX(id) FROM game_session",Long.class);jdbc.update("INSERT INTO game_engine_state(game_id,engine_version,batch_id,admission_json,phase,template_hash) VALUES(?,'EVENT_V2',?,?,'MIDDLE','isolated')",game,"CORE_7_QUEST_014",EngineStore.json(java.util.Map.of("engineVersion","EVENT_V2","batchId","CORE_7_QUEST_014")));jdbc.update("INSERT INTO game_player(game_id,user_id,initial_character_id,turn_order,current_cell_id) VALUES(?,?,105,1,90000101)",game,user);return jdbc.queryForObject("SELECT MAX(id) FROM game_player",Long.class);}
    int column(JdbcTemplate jdbc,String table,String column){return jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME=? AND COLUMN_NAME=?",Integer.class,table,column);}
    void execute(JdbcTemplate jdbc,String path)throws Exception{for(String sql:read(path).replaceAll("(?m)^--.*$","").split(";"))if(!sql.isBlank())jdbc.execute(sql);}
    void rollback(JdbcTemplate jdbc)throws Exception{String sql=read("db/event_v2_deck_lifecycle_rollback.sql");jdbc.execute(sql.substring(sql.indexOf("CREATE PROCEDURE"),sql.indexOf("END$$")+3));try{jdbc.execute("CALL rollback_empty_deck_lifecycle()");}finally{jdbc.execute("DROP PROCEDURE rollback_empty_deck_lifecycle");}}
    String read(String path)throws Exception{try(var in=new ClassPathResource(path).getInputStream()){return new String(in.readAllBytes(),StandardCharsets.UTF_8);}}
}
