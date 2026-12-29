package com.ariaplume.es.game.engine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.core.io.ClassPathResource;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

// 存储过程和真实 InnoDB 外键回退只在已核定的隔离 MySQL 上验证，不用 H2 冒充。
@EnabledIfEnvironmentVariable(named="ES_ENGINE_V2_MYSQL_URL",matches=".+")
class EngineMigrationMySqlTest {
    @Test void activeDicePreflightAndEmptyRollbackPreserveTemplatesAndConstraints() throws Exception {
        var jdbc=new JdbcTemplate(EngineTestDatabase.create());long partners=jdbc.queryForObject("SELECT COUNT(*) FROM partner_config",Long.class);
        for(String statement:read("db/event_v2_active_dice_preflight.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(statement);
        String sql=read("db/event_v2_active_dice_rollback.sql");jdbc.execute(sql.substring(sql.indexOf("CREATE PROCEDURE"),sql.indexOf("END$$")+3));
        try{jdbc.execute("CALL rollback_event_v2_active_dice()");}finally{jdbc.execute("DROP PROCEDURE rollback_event_v2_active_dice");}
        assertEquals(partners,jdbc.queryForObject("SELECT COUNT(*) FROM partner_config",Long.class));assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='pending_game_check' AND COLUMN_NAME='business_type'",Integer.class));
        assertEquals("NO",jdbc.queryForObject("SELECT IS_NULLABLE FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='pending_game_check' AND COLUMN_NAME='quest_id'",String.class));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='pending_game_check' AND INDEX_NAME='uk_pending_game_check_active_player' AND COLUMN_NAME='active_player_id'",Integer.class));
    }
    @Test void activeDiceRollbackRefusesFrozenNewBatchEvenWithoutPendingCheck() throws Exception {
        var jdbc=new JdbcTemplate(EngineTestDatabase.create());jdbc.update("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,'unused','重投迁移')","rerollrollback_"+UUID.randomUUID());long user=jdbc.queryForObject("SELECT MAX(id) FROM app_user",Long.class);
        jdbc.update("INSERT INTO game_session(map_config_id,status,current_round,current_turn_user_id,current_turn_seq,state_version) VALUES(900001,'RUNNING',1,?,1,1)",user);long game=jdbc.queryForObject("SELECT MAX(id) FROM game_session",Long.class);
        jdbc.update("INSERT INTO game_engine_state(game_id,engine_version,batch_id,admission_json,phase,template_hash,init_complete) VALUES(?,'EVENT_V2',?,?,'INITIALIZING','test',0)",game,EngineAdmission.BATCH,EngineStore.json(EngineAdmission.manifest()));
        String sql=read("db/event_v2_active_dice_rollback.sql");jdbc.execute(sql.substring(sql.indexOf("CREATE PROCEDURE"),sql.indexOf("END$$")+3));
        try{assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.execute("CALL rollback_event_v2_active_dice()"));}finally{jdbc.execute("DROP PROCEDURE rollback_event_v2_active_dice");}
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM game_engine_state WHERE game_id=?",Integer.class,game));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='pending_game_check' AND COLUMN_NAME='authorization_round'",Integer.class));
    }
    @Test void readOnlyPreflightAndEmptyRollbackPreserveTemplatesAccountsAndOldGames() throws Exception {
        var jdbc=new JdbcTemplate(EngineTestDatabase.create());
        for(String statement:read("db/game_engine_v2_preflight.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(statement);
        long items=jdbc.queryForObject("SELECT COUNT(*) FROM item_config",Long.class);
        jdbc.update("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,'unused','回退保护')","rollback_"+UUID.randomUUID());
        long user=jdbc.queryForObject("SELECT MAX(id) FROM app_user",Long.class);
        jdbc.update("INSERT INTO game_session(map_config_id,status,current_round,current_turn_user_id,current_turn_seq,state_version) VALUES(1,'RUNNING',1,?,1,1)",user);
        procedure(jdbc);
        try{jdbc.execute("CALL rollback_empty_engine_v2()");}finally{jdbc.execute("DROP PROCEDURE rollback_empty_engine_v2");}
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_engine_state'",Integer.class));
        assertEquals(items,jdbc.queryForObject("SELECT COUNT(*) FROM item_config",Long.class));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM app_user",Integer.class));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM game_session",Integer.class));
    }
    @Test void rollbackRefusesWhenAnyNewHistoryExistsWithoutDroppingTables() throws Exception {
        var jdbc=new JdbcTemplate(EngineTestDatabase.create());
        jdbc.update("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,'unused','保留历史')","rollback_"+UUID.randomUUID());long user=jdbc.queryForObject("SELECT MAX(id) FROM app_user",Long.class);
        jdbc.update("INSERT INTO game_session(map_config_id,status,current_round,current_turn_user_id,current_turn_seq,state_version) VALUES(900001,'RUNNING',1,?,1,1)",user);long game=jdbc.queryForObject("SELECT MAX(id) FROM game_session",Long.class);
        jdbc.update("INSERT INTO game_engine_state(game_id,engine_version,batch_id,admission_json,phase,template_hash,init_complete) VALUES(?,'EVENT_V2','CORE_1',?,'INITIALIZING','test',0)",game,EngineStore.json(java.util.Map.of("engineVersion","EVENT_V2","batchId","CORE_1")));
        procedure(jdbc);
        try{assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.execute("CALL rollback_empty_engine_v2()"));}finally{jdbc.execute("DROP PROCEDURE rollback_empty_engine_v2");}
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM game_engine_state",Integer.class));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_copy_cell'",Integer.class));
    }
    @Test void connectionBackfillUsesDatabaseTimeOnceAndRollbackRefusesHistory() throws Exception {
        var jdbc=new JdbcTemplate(EngineTestDatabase.create());
        jdbc.update("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,'unused','心跳迁移')","migration_"+UUID.randomUUID());long user=jdbc.queryForObject("SELECT MAX(id) FROM app_user",Long.class);
        jdbc.update("INSERT INTO game_session(map_config_id,status,current_round,current_turn_user_id,current_turn_seq,state_version) VALUES(900001,'RUNNING',1,?,1,1)",user);long game=jdbc.queryForObject("SELECT MAX(id) FROM game_session",Long.class);
        jdbc.update("INSERT INTO game_player(game_id,user_id,initial_character_id,turn_order,current_cell_id,is_connected,disconnected_at) VALUES(?,?,105,1,90000101,0,'2020-01-01 00:00:00')",game,user);long player=jdbc.queryForObject("SELECT MAX(id) FROM game_player",Long.class);
        jdbc.update("INSERT INTO game_player_runtime(player_id,game_id) VALUES(?,?)",player,game);
        String backfill=java.util.Arrays.stream(read("db/core1_connection_leases.sql").replaceAll("(?m)^--.*$","").split(";")).filter(s->s.stripLeading().startsWith("UPDATE game_player_runtime")).findFirst().orElseThrow();jdbc.execute(backfill);
        Object deadline=jdbc.queryForObject("SELECT connection_grace_until FROM game_player_runtime WHERE player_id=?",Object.class,player);assertNotNull(deadline);
        jdbc.execute(backfill);assertEquals(deadline,jdbc.queryForObject("SELECT connection_grace_until FROM game_player_runtime WHERE player_id=?",Object.class,player));
        assertEquals(0,jdbc.queryForObject("SELECT is_connected FROM game_player WHERE id=?",Integer.class,player));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM game_player WHERE id=? AND disconnected_at='2020-01-01 00:00:00'",Integer.class,player));
        assertEquals(6,jdbc.queryForObject("SELECT DATETIME_PRECISION FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_player' AND COLUMN_NAME='disconnected_at'",Integer.class));
        String original=read("db/game_engine_v2_rollback.sql");jdbc.execute(original.substring(original.indexOf("CREATE PROCEDURE"),original.indexOf("END$$")+3));
        try{assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.execute("CALL rollback_empty_engine_v2()"));}finally{jdbc.execute("DROP PROCEDURE rollback_empty_engine_v2");}
        // 即使没有租约行，首次宽限到期生成的连接事件也必须保留，不能自动回退。
        jdbc.update("INSERT INTO game_event_log(game_id,player_id,event_type,source_type,action_type,operation_id,state_version,event_sequence,origin) VALUES(?,?,'PLAYER_DISCONNECTED','SYSTEM','CONNECTION_STATE_CHANGED',?,1,1,'SYSTEM')",game,player,UUID.randomUUID().toString());
        String guard=read("db/core1_connection_rollback.sql");jdbc.execute(guard.substring(guard.indexOf("CREATE PROCEDURE"),guard.indexOf("END$$")+3));
        try{assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.execute("CALL rollback_empty_core1_connections()"));}finally{jdbc.execute("DROP PROCEDURE rollback_empty_core1_connections");}
        jdbc.update("INSERT INTO game_player_connection(game_id,player_id,client_instance_id,connection_id,last_heartbeat_at,expires_at) VALUES(?,?,'migration',?,NOW(6),TIMESTAMPADD(SECOND,15,NOW(6)))",game,player,UUID.randomUUID().toString());
        String sql=read("db/core1_connection_rollback.sql");jdbc.execute(sql.substring(sql.indexOf("CREATE PROCEDURE"),sql.indexOf("END$$")+3));
        try{assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.execute("CALL rollback_empty_core1_connections()"));}finally{jdbc.execute("DROP PROCEDURE rollback_empty_core1_connections");}
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM game_player_connection",Integer.class));
    }
    private void procedure(JdbcTemplate jdbc) throws Exception {
        String connectionRollback=read("db/core1_connection_rollback.sql");
        jdbc.execute(connectionRollback.substring(connectionRollback.indexOf("CREATE PROCEDURE"),connectionRollback.indexOf("END$$")+3));
        try{jdbc.execute("CALL rollback_empty_core1_connections()");}finally{jdbc.execute("DROP PROCEDURE rollback_empty_core1_connections");}
        String sql=read("db/game_engine_v2_rollback.sql");int start=sql.indexOf("CREATE PROCEDURE"),end=sql.indexOf("END$$");jdbc.execute(sql.substring(start,end+3));
    }
    private String read(String name) throws Exception{try(var in=new ClassPathResource(name).getInputStream()){return new String(in.readAllBytes(),StandardCharsets.UTF_8);}}
}
