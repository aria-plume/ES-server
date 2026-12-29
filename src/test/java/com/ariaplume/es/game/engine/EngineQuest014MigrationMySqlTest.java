package com.ariaplume.es.game.engine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

// 仅在已核验隔离MySQL执行真实DDL和存储过程；不把H2当作迁移验收。
@EnabledIfEnvironmentVariable(named="ES_ENGINE_V2_MYSQL_URL",matches=".+")
class EngineQuest014MigrationMySqlTest {
    @Test void migrationAndRollbackPreserveOldRuntimeAndTemplates()throws Exception{
        var jdbc=new JdbcTemplate(EngineTestDatabase.create());long game=oldGame(jdbc,"CORE_6_QUEST_049"),user=jdbc.queryForObject("SELECT current_turn_user_id FROM game_session WHERE id=?",Long.class,game);
        jdbc.update("INSERT INTO game_player(game_id,user_id,initial_character_id,turn_order,current_cell_id) VALUES(?,?,105,1,90000101)",game,user);long player=jdbc.queryForObject("SELECT MAX(id) FROM game_player",Long.class),quest=jdbc.queryForObject("SELECT id FROM quest_config WHERE quest_code='OFFICIAL_QUEST_050'",Long.class);
        jdbc.update("INSERT INTO player_quest(game_id,player_id,quest_id,progress,status) VALUES(?,?,?,1,'IN_PROGRESS')",game,player,quest);long instance=jdbc.queryForObject("SELECT MAX(id) FROM player_quest",Long.class);
        jdbc.update("INSERT INTO game_quest_runtime(player_quest_id,game_id,accepted_personal_turn,accepted_phase,accepted_event_id,last_counted_turn) VALUES(?,?,1,'MIDDLE',0,2)",instance,game);long templates=jdbc.queryForObject("SELECT COUNT(*) FROM quest_config",Long.class);
        rollback(jdbc);assertEquals(0,column(jdbc));statements(jdbc,"db/event_v2_quest014_preflight.sql");statements(jdbc,"db/event_v2_quest014_stay.sql");assertEquals(1,column(jdbc));assertNull(jdbc.queryForObject("SELECT stay_state_json FROM game_quest_runtime WHERE player_quest_id=?",Object.class,instance));assertEquals(1,jdbc.queryForObject("SELECT progress FROM player_quest WHERE id=?",Integer.class,instance));assertEquals(2,jdbc.queryForObject("SELECT last_counted_turn FROM game_quest_runtime WHERE player_quest_id=?",Integer.class,instance));assertEquals(templates,jdbc.queryForObject("SELECT COUNT(*) FROM quest_config",Long.class));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM app_user",Integer.class));
    }
    @Test void rollbackRefusesCore7EvenWithoutAcceptedTask()throws Exception{var jdbc=new JdbcTemplate(EngineTestDatabase.create());oldGame(jdbc,EngineAdmission.BATCH);assertThrows(DataAccessException.class,()->rollback(jdbc));assertEquals(1,column(jdbc));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM game_engine_state",Integer.class));}
    @Test void readOnlyPreflightMatchesUniqueIndependentHallAndConfirmedRule()throws Exception{var jdbc=new JdbcTemplate(EngineTestDatabase.create());long count=jdbc.queryForObject("SELECT COUNT(*) FROM quest_config",Long.class);statements(jdbc,"db/event_v2_quest014_preflight.sql");assertEquals(count,jdbc.queryForObject("SELECT COUNT(*) FROM quest_config",Long.class));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM map_cell WHERE map_id=900001 AND FIND_IN_SET('CITY_HALL',interaction_tags)>0",Integer.class));assertEquals(2,jdbc.queryForObject("SELECT target_count FROM quest_config WHERE quest_code='OFFICIAL_QUEST_014'",Integer.class));}
    private long oldGame(JdbcTemplate jdbc,String batch){jdbc.update("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,'unused','停留迁移隔离')","staymigration_"+UUID.randomUUID());long user=jdbc.queryForObject("SELECT MAX(id) FROM app_user",Long.class);jdbc.update("INSERT INTO game_session(map_config_id,status,current_round,current_turn_user_id,current_turn_seq,state_version) VALUES(900001,'RUNNING',1,?,1,1)",user);long game=jdbc.queryForObject("SELECT MAX(id) FROM game_session",Long.class);jdbc.update("INSERT INTO game_engine_state(game_id,engine_version,batch_id,admission_json,phase,template_hash,init_complete) VALUES(?,'EVENT_V2',?,?,'INITIALIZING','test',0)",game,batch,EngineStore.json(java.util.Map.of("engineVersion","EVENT_V2","batchId",batch)));return game;}
    private int column(JdbcTemplate jdbc){return jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_quest_runtime' AND COLUMN_NAME='stay_state_json'",Integer.class);}
    private void statements(JdbcTemplate jdbc,String name)throws Exception{for(String sql:read(name).replaceAll("(?m)^--.*$","").split(";"))if(!sql.isBlank())jdbc.execute(sql);}
    private void rollback(JdbcTemplate jdbc)throws Exception{String sql=read("db/event_v2_quest014_rollback.sql");jdbc.execute(sql.substring(sql.indexOf("CREATE PROCEDURE"),sql.indexOf("END$$")+3));try{jdbc.execute("CALL rollback_empty_quest014_stay()");}finally{jdbc.execute("DROP PROCEDURE rollback_empty_quest014_stay");}}
    private String read(String name)throws Exception{try(var in=new ClassPathResource(name).getInputStream()){return new String(in.readAllBytes(),StandardCharsets.UTF_8);}}
}
