package com.ariaplume.es.game.engine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

// 真正执行 MySQL 增量及保护回退，不将 H2 外键测试冒充生产 DDL 验证。
@EnabledIfEnvironmentVariable(named="ES_ENGINE_V2_MYSQL_URL",matches=".+")
class EnginePublicMapMigrationMySqlTest {
    final EngineDeckMigrationMySqlTest scripts=new EngineDeckMigrationMySqlTest();
    void procedure(JdbcTemplate jdbc,String file,String name)throws Exception{
        String sql=scripts.read("db/"+file+".sql");jdbc.execute(sql.substring(sql.indexOf("CREATE PROCEDURE"),sql.indexOf("END$$")+3));
        try{jdbc.execute("CALL "+name+"()");}finally{jdbc.execute("DROP PROCEDURE "+name);}
    }
    void up(JdbcTemplate j)throws Exception{procedure(j,"event_v2_public_map","migrate_public_map_runtime");}
    void down(JdbcTemplate j)throws Exception{procedure(j,"event_v2_public_map_rollback","rollback_public_map_runtime");}
    int key(JdbcTemplate j,String name){return j.queryForObject("SELECT COUNT(*) FROM information_schema.REFERENTIAL_CONSTRAINTS WHERE CONSTRAINT_SCHEMA=DATABASE() AND TABLE_NAME='game_cell_runtime' AND CONSTRAINT_NAME=?",Integer.class,name);}

    @Test void preservesOldRuntimeAndCopiesAndAllowsNewRuntimeWithoutCopies()throws Exception{
        var j=new JdbcTemplate(EngineTestDatabase.create());down(j);long player=scripts.oldPlayer(j),game=j.queryForObject("SELECT game_id FROM game_player WHERE id=?",Long.class,player);
        j.update("INSERT INTO game_copy_cell(game_id,source_id,logical_code,admitted,config_json) VALUES(?,90000101,'OLD_CELL',1,'{}')",game);
        j.update("INSERT INTO game_cell_runtime(game_id,cell_id,investigation_available) VALUES(?,90000101,0)",game);
        long count=j.queryForObject("SELECT COUNT(*) FROM map_cell",Long.class);up(j);
        assertEquals(0,key(j,"fk_cell_runtime_copy"));assertEquals(1,key(j,"fk_cell_runtime_game"));assertEquals(1,key(j,"fk_cell_runtime_public_cell"));
        assertEquals(0,j.queryForObject("SELECT investigation_available FROM game_cell_runtime WHERE game_id=?",Integer.class,game));assertEquals(1,j.queryForObject("SELECT COUNT(*) FROM game_copy_cell WHERE game_id=?",Integer.class,game));
        j.update("INSERT INTO game_cell_runtime(game_id,cell_id) VALUES(?,90000102)",game);
        assertThrows(DataAccessException.class,()->j.update("INSERT INTO game_cell_runtime(game_id,cell_id) VALUES(?,999999999)",game));
        assertThrows(DataAccessException.class,()->j.update("INSERT INTO game_cell_runtime(game_id,cell_id) VALUES(999999999,90000103)"));
        assertThrows(DataAccessException.class,()->down(j));assertEquals(1,key(j,"fk_cell_runtime_public_cell"));assertEquals(count,j.queryForObject("SELECT COUNT(*) FROM map_cell",Long.class));
    }
    @Test void orphanOrCrossMapLegacyStateStopsBeforeAlteringConstraints()throws Exception{
        var j=new JdbcTemplate(EngineTestDatabase.create());down(j);long player=scripts.oldPlayer(j),game=j.queryForObject("SELECT game_id FROM game_player WHERE id=?",Long.class,player);
        j.update("INSERT INTO game_copy_cell(game_id,source_id,logical_code,admitted,config_json) VALUES(?,100001,'CROSS_MAP',1,'{}')",game);
        j.update("INSERT INTO game_cell_runtime(game_id,cell_id) VALUES(?,100001)",game);
        assertThrows(DataAccessException.class,()->up(j));assertEquals(1,key(j,"fk_cell_runtime_copy"));assertEquals(0,key(j,"fk_cell_runtime_game"));
    }
    @Test void unexpectedStructureAndExperimentalBatchRequireManualReview()throws Exception{
        var j=new JdbcTemplate(EngineTestDatabase.create());down(j);j.execute("ALTER TABLE game_cell_runtime ADD extra_column INT");
        assertThrows(DataAccessException.class,()->up(j));assertEquals(1,key(j,"fk_cell_runtime_copy"));j.execute("ALTER TABLE game_cell_runtime DROP COLUMN extra_column");
        scripts.oldPlayer(j);j.update("UPDATE game_engine_state SET batch_id='CORE_10_PUBLIC_MAP'");assertThrows(DataAccessException.class,()->up(j));assertEquals(1,key(j,"fk_cell_runtime_copy"));
    }
    @Test void emptyRollbackAndReapplyPreserveAllConfiguration()throws Exception{
        var j=new JdbcTemplate(EngineTestDatabase.create());String before=EngineStore.json(j.queryForList("SELECT * FROM map_cell ORDER BY id"))+EngineStore.json(j.queryForList("SELECT * FROM map_edge ORDER BY id"));
        down(j);assertEquals(1,key(j,"fk_cell_runtime_copy"));up(j);assertEquals(1,key(j,"fk_cell_runtime_public_cell"));
        assertEquals(before,EngineStore.json(j.queryForList("SELECT * FROM map_cell ORDER BY id"))+EngineStore.json(j.queryForList("SELECT * FROM map_edge ORDER BY id")));
    }
}
