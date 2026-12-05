package com.ariaplume.es.game.engine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

// 真实执行MySQL生成列DDL与保护回退，H2不计入迁移证据。
@EnabledIfEnvironmentVariable(named="ES_ENGINE_V2_MYSQL_URL",matches=".+")
class EngineQuestSubmissionMigrationMySqlTest {
    @Test void oldStructureUpgradeRepeatAndProtectedRollbackPreserveHistoricalRows()throws Exception{
        var jdbc=new JdbcTemplate(EngineTestDatabase.create());rollback(jdbc);
        assertFalse(expression(jdbc).contains("READY_TO_SUBMIT"));
        String templates=EngineStore.json(jdbc.queryForList("SELECT * FROM quest_config ORDER BY id"));
        jdbc.update("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,'unused','提交迁移隔离')","submission_"+UUID.randomUUID());
        long user=jdbc.queryForObject("SELECT MAX(id) FROM app_user",Long.class);
        jdbc.update("INSERT INTO game_session(map_config_id,status,current_round,current_turn_user_id,current_turn_seq,state_version) VALUES(900001,'RUNNING',1,?,1,1)",user);
        long game=jdbc.queryForObject("SELECT MAX(id) FROM game_session",Long.class);
        jdbc.update("INSERT INTO game_player(game_id,user_id,initial_character_id,turn_order,current_cell_id) VALUES(?,?,105,1,90000101)",game,user);
        long player=jdbc.queryForObject("SELECT MAX(id) FROM game_player",Long.class),quest=jdbc.queryForObject("SELECT id FROM quest_config WHERE quest_code='OFFICIAL_QUEST_042'",Long.class);
        jdbc.update("INSERT INTO player_quest(game_id,player_id,quest_id,progress,status) VALUES(?,?,?,1,'COMPLETED')",game,player,quest);
        jdbc.update("INSERT INTO player_quest(game_id,player_id,quest_id,progress,status) VALUES(?,?,?,1,'READY_TO_SUBMIT')",game,player,quest);
        String history=history(jdbc);
        statements(jdbc,"db/event_v2_quest_submission_preflight.sql");statements(jdbc,"db/event_v2_quest_submission.sql");statements(jdbc,"db/event_v2_quest_submission.sql");
        assertTrue(expression(jdbc).contains("READY_TO_SUBMIT"));
        assertThrows(RuntimeException.class,()->jdbc.update("INSERT INTO player_quest(game_id,player_id,quest_id,progress,status) VALUES(?,?,?,0,'IN_PROGRESS')",game,player,quest));
        assertThrows(RuntimeException.class,()->rollback(jdbc));
        assertEquals(quest,jdbc.queryForObject("SELECT active_quest_id FROM player_quest WHERE status='READY_TO_SUBMIT'",Long.class));
        assertEquals(history,history(jdbc));assertEquals(templates,EngineStore.json(jdbc.queryForList("SELECT * FROM quest_config ORDER BY id")));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM app_user",Integer.class));
    }
    private String history(JdbcTemplate jdbc){return EngineStore.json(jdbc.queryForList("SELECT * FROM player_quest ORDER BY id").stream().map(row->{var copy=new java.util.LinkedHashMap<>(row);copy.remove("active_quest_id");return copy;}).toList());}
    private String expression(JdbcTemplate jdbc){return jdbc.queryForObject("SELECT generation_expression FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='player_quest' AND column_name='active_quest_id'",String.class);}
    private void statements(JdbcTemplate jdbc,String path)throws Exception{for(String s:read(path).replaceAll("(?m)^--.*$","").split(";"))if(!s.isBlank())jdbc.execute(s);}
    private void rollback(JdbcTemplate jdbc)throws Exception{String sql=read("db/event_v2_quest_submission_rollback.sql");jdbc.execute(sql.substring(sql.indexOf("CREATE PROCEDURE"),sql.indexOf("END$$")+3));try{jdbc.execute("CALL rollback_empty_quest_submission()");}finally{jdbc.execute("DROP PROCEDURE rollback_empty_quest_submission");}}
    private String read(String path)throws Exception{try(var in=new ClassPathResource(path).getInputStream()){return new String(in.readAllBytes(),StandardCharsets.UTF_8);}}
}
