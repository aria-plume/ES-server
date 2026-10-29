package com.ariaplume.es.game.engine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

// 真实MySQL验证DDL、逻辑键和历史主键；不连接默认应用数据源。
@EnabledIfEnvironmentVariable(named="ES_ENGINE_V2_MYSQL_URL",matches=".+")
class EngineMultiObjectiveMigrationMySqlTest {
    @Test void migrationPreservesOldMainIdentityAndProgress() throws Exception {
        var jdbc=new JdbcTemplate(EngineTestDatabase.create());long game=game(jdbc);
        jdbc.update("INSERT INTO game_copy_quest(game_id,source_id,logical_code,config_json,admitted) VALUES(?,49,'OLD_QUEST','{}',1)",game);
        long parent=jdbc.queryForObject("SELECT MAX(id) FROM game_copy_quest",Long.class);
        jdbc.update("INSERT INTO game_copy_quest_objective(game_id,source_id,logical_code,config_json,parent_copy_id,admitted) VALUES(?,-49,'OLD_QUEST:MAIN','{}',?,1)",game,parent);
        long id=jdbc.queryForObject("SELECT MAX(id) FROM game_copy_quest_objective",Long.class);
        jdbc.update("INSERT INTO player_quest_objective_progress(player_quest_id,objective_id,completed_count,internal_count) VALUES(123,?,0,2)",id);
        jdbc.update("INSERT INTO quest_event_consumption(event_id,player_quest_id,objective_id) VALUES(456,123,?)",id);
        rollback(jdbc);
        statements(jdbc,"db/event_v2_multi_objectives_preflight.sql");
        statements(jdbc,"db/event_v2_multi_objectives.sql");
        assertEquals(id,jdbc.queryForObject("SELECT id FROM game_copy_quest_objective WHERE game_id=? AND source_id=-49",Long.class,game));
        assertEquals(2,jdbc.queryForObject("SELECT internal_count FROM player_quest_objective_progress WHERE player_quest_id=123 AND objective_id=?",Integer.class,id));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM quest_event_consumption WHERE event_id=456 AND objective_id=?",Integer.class,id));
        for(String key:new String[]{"SPEED","SOCIAL","MAGIC"})jdbc.update("INSERT INTO game_copy_quest_objective(game_id,source_id,logical_code,config_json,parent_copy_id,admitted) VALUES(?,NULL,?,'{}',?,1)",game,"OFFICIAL_QUEST_049:ATTRIBUTE:"+key,parent);
        assertEquals(3,jdbc.queryForObject("SELECT COUNT(*) FROM game_copy_quest_objective WHERE game_id=? AND source_id IS NULL",Integer.class,game));
        assertThrows(DataAccessException.class,()->jdbc.update("INSERT INTO game_copy_quest_objective(game_id,source_id,logical_code,config_json,parent_copy_id,admitted) VALUES(?,NULL,'OFFICIAL_QUEST_049:ATTRIBUTE:SPEED','{}',?,1)",game,parent));
        assertThrows(DataAccessException.class,()->rollback(jdbc));
        assertEquals("YES",jdbc.queryForObject("SELECT IS_NULLABLE FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_copy_quest_objective' AND COLUMN_NAME='source_id'",String.class));
    }
    @Test void emptyRollbackRestoresOldConstraintWithoutDeletingTemplates() throws Exception {
        var jdbc=new JdbcTemplate(EngineTestDatabase.create());long templates=jdbc.queryForObject("SELECT COUNT(*) FROM quest_config",Long.class);
        statements(jdbc,"db/event_v2_multi_objectives_preflight.sql");rollback(jdbc);
        assertEquals("NO",jdbc.queryForObject("SELECT IS_NULLABLE FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_copy_quest_objective' AND COLUMN_NAME='source_id'",String.class));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_copy_quest_objective' AND INDEX_NAME='uk_copy_quest_objective_logical'",Integer.class));
        assertEquals(templates,jdbc.queryForObject("SELECT COUNT(*) FROM quest_config",Long.class));
    }
    @Test void rollbackRefusesNewBatchEvenBeforeFirstGoal() throws Exception {
        var jdbc=new JdbcTemplate(EngineTestDatabase.create());long game=game(jdbc);
        jdbc.update("INSERT INTO game_engine_state(game_id,engine_version,batch_id,admission_json,phase,template_hash,init_complete) VALUES(?,'EVENT_V2',?,?,'INITIALIZING','test',0)",game,EngineAdmission.BATCH,EngineStore.json(EngineAdmission.manifest()));
        assertThrows(DataAccessException.class,()->rollback(jdbc));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM game_engine_state WHERE game_id=?",Integer.class,game));
        assertEquals("YES",jdbc.queryForObject("SELECT IS_NULLABLE FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_copy_quest_objective' AND COLUMN_NAME='source_id'",String.class));
    }
    private long game(JdbcTemplate jdbc){jdbc.update("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,'unused','多目标迁移')","goalmigration_"+UUID.randomUUID());long user=jdbc.queryForObject("SELECT MAX(id) FROM app_user",Long.class);jdbc.update("INSERT INTO game_session(map_config_id,status,current_round,current_turn_user_id,current_turn_seq,state_version) VALUES(900001,'RUNNING',1,?,1,1)",user);return jdbc.queryForObject("SELECT MAX(id) FROM game_session",Long.class);}
    private void statements(JdbcTemplate jdbc,String name)throws Exception{for(String sql:read(name).replaceAll("(?m)^--.*$","").split(";"))if(!sql.isBlank())jdbc.execute(sql);}
    private void rollback(JdbcTemplate jdbc)throws Exception{String sql=read("db/event_v2_multi_objectives_rollback.sql");jdbc.execute(sql.substring(sql.indexOf("CREATE PROCEDURE"),sql.indexOf("END$$")+3));try{jdbc.execute("CALL rollback_empty_multi_objectives()");}finally{jdbc.execute("DROP PROCEDURE rollback_empty_multi_objectives");}}
    private String read(String name)throws Exception{try(var in=new ClassPathResource(name).getInputStream()){return new String(in.readAllBytes(),StandardCharsets.UTF_8);}}
}
