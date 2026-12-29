package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@EnabledIfEnvironmentVariable(named="ES_ENGINE_V2_MYSQL_URL",matches=".+")
class Core9RuntimeCleanupMySqlTest {
    @TestConfiguration static class Database {@Bean @Primary DataSource cleanupDataSource() throws Exception{return EngineTestDatabase.create();}}
    @Autowired EngineStore store;
    @Autowired AutowireCapableBeanFactory beans;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    final List<String> protectedTables=List.of("app_user","boss_config","character_config","investigation_card_config","investigation_config","item_config","map_cell","map_edge","partner_attribute","partner_config","partner_recruit_condition","partner_skill","quest_config","quest_event_objective_config","quest_point_config","work_config");
    String sql;
    List<String> runtime;
    long owner,other;
    Path evidence;
    Path lastNativeLog;
    @BeforeEach void seed() throws Exception {
        beans.autowireBean(f);f.users=users;f.start();
        owner=n(store.player(f.game,f.first),"user_id");other=n(store.player(f.game,f.second),"user_id");
        f.accept(f.q38);f.at("WEATHER_FACTORY");f.act("WORK",Map.of("attributeType","MAGIC"));
        long ended=f.initializer.expiredRoom(f.room());store.jdbc().update("UPDATE game_session SET status='FINISHED' WHERE id=?",ended);
        store.changed("UPDATE room SET status='WAITING',current_game_id=NULL,character_selection_deadline=NULL WHERE current_game_id=?",ended);
        store.insert("INSERT INTO app_user(username,password_hash,nickname) VALUES(?,'unused','仅账号保护夹具')","protected_"+UUID.randomUUID());
        long waiting=f.room();store.changed("UPDATE room SET status='WAITING',character_selection_deadline=NULL WHERE id=?",waiting);
        sql=new org.springframework.core.io.ClassPathResource("db/core9_runtime_cleanup.sql").getContentAsString(StandardCharsets.UTF_8);
        runtime=Pattern.compile("(?m)^DELETE r FROM `([^`]+)`").matcher(sql).results().map(m->m.group(1)).toList();
        assertEquals(66,runtime.size());assertEquals(66,new HashSet<>(runtime).size());
        // 仅为清除验收填充旧表；不是游戏游玩或任务进度验收，不连接默认数据源。
        var rootFirst=new ArrayList<>(runtime);Collections.reverse(rootFirst);
        for(String table:rootFirst)if(count(table)==0)seedOwnedRow(table);
        for(String table:runtime)assertTrue(count(table)>0,"清除前真实覆盖："+table);
        // 正式库没有旧的反向房间列，所有原生验证都必须在相同条件下执行。
        store.jdbc().execute("ALTER TABLE game_session DROP COLUMN room_id");
        assertEquals(0,n(store.one("SELECT COUNT(*) c FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='game_session' AND column_name='room_id'"),"c"));
        assertTrue(store.rows("SELECT id FROM game_session WHERE status='RUNNING'").size()>0);
        assertTrue(store.rows("SELECT id FROM game_session WHERE status='FINISHED'").size()>0);
        assertTrue(store.rows("SELECT id FROM item_config WHERE id=1041").size()>0);
        evidence=Path.of(System.getProperty("es.cleanup.evidence","target/core9-cleanup"));Files.createDirectories(evidence);
    }
    @Test void 原生客户端清除全部运行记录并保护所有账号配置且可再开正式对局() throws Exception {
        store.jdbc().execute("ALTER TABLE app_user ADD isolated_extra_note VARCHAR(64) NOT NULL DEFAULT 'PRESERVED'");
        store.jdbc().execute("CREATE TABLE schema_version(id BIGINT PRIMARY KEY,version VARCHAR(64) NOT NULL) ENGINE=InnoDB");store.jdbc().update("INSERT INTO schema_version VALUES(1,'CORE9_ISOLATED_METADATA')");
        String protectedBefore=protectedDigest();long accounts=count("app_user");var before=counts();
        assertEquals(0,nativeSql("success",1,false),()->readLog());assertTrue(readLog().contains("COMMITTED"));
        for(String table:runtime)assertEquals(0,count(table),table);
        assertEquals(accounts,count("app_user"));assertEquals(protectedBefore,protectedDigest());
        assertEquals(0,nativeSql("repeat-empty",1,false),()->readLog());
        for(String table:runtime)assertEquals(0,count(table),table);
        assertEquals(protectedBefore,protectedDigest());
        assertEquals("CORE9_ISOLATED_METADATA",s(store.one("SELECT version FROM schema_version WHERE id=1"),"version"));
        long room=store.insert("INSERT INTO room(room_name,owner_user_id,status,character_selection_deadline) VALUES('清除后正式验证',?,'CHARACTER_SELECTING',?)",owner,LocalDateTime.now().minusSeconds(1));
        store.insert("INSERT INTO room_member(room_id,user_id,seat_no,member_role,ready_status,selected_character_id) VALUES(?,?,1,'OWNER','READY',105)",room,owner);
        store.insert("INSERT INTO room_member(room_id,user_id,seat_no,member_role,ready_status,selected_character_id) VALUES(?,?,2,'MEMBER','READY',109)",room,other);
        long game=f.initializer.expiredRoom(room);assertEquals(EngineAdmission.BATCH,s(store.state(game),"batch_id"));
        assertEquals(6,store.rows("SELECT id FROM game_partner_card WHERE game_id=?",game).size());
        assertEquals(42,store.rows("SELECT id FROM game_item_card WHERE game_id=?",game).size());
        assertEquals(24,store.rows("SELECT id FROM game_quest_deck WHERE game_id=?",game).size());
        long player=n(store.state(game),"current_player_id");assertEquals(2,f.games.getPlayerView(game,n(store.player(game,player),"user_id")==owner?"first":"second").getPlayers().size());
        assertEquals(protectedBefore,protectedDigest());
        writeEvidence("cleanup-success.json",Map.of("beforeCounts",before,"clearedRuntimeTables",runtime,"protectedTables",protectedTables,"protectedDigestBefore",protectedBefore,"protectedDigestAfter",protectedDigest(),"accountsPreserved",accounts,"newGameId",game,"batch",EngineAdmission.BATCH,"nativeClient",true));
    }
    @Test void 演练模式执行真实删除后回滚且重复演练不改变内容() throws Exception {
        String before=allDigest();assertEquals(0,nativeSql("dry-run-one",0,false),()->readLog());assertTrue(readLog().contains("ROLLED_BACK"));assertEquals(before,allDigest());
        assertEquals(0,nativeSql("dry-run-two",0,false));assertEquals(before,allDigest());
    }
    @Test void 无旧房间列时原生预检列全独立对局和等待房间且演练不改内容() throws Exception {
        long detached=f.initializer.expiredRoom(f.room());
        store.changed("UPDATE room SET status='WAITING',current_game_id=NULL,character_selection_deadline=NULL WHERE current_game_id=?",detached);
        var games=store.rows("SELECT id,status FROM game_session ORDER BY id");
        var rooms=store.rows("SELECT id,room_name,status,current_game_id FROM room ORDER BY id");
        assertTrue(rooms.stream().anyMatch(r->"WAITING".equals(s(r,"status"))));
        String before=allDigest();assertEquals(0,nativeSql("no-legacy-column-preflight",0,false),()->readLog());assertEquals(before,allDigest());
        String log=readLog().replace("\r\n","\n");
        for(var game:games){assertTrue(log.contains(n(game,"id")+"\t"+s(game,"status")+"\n"));
            var current=rooms.stream().filter(r->r.get("current_game_id")!=null && n(r,"current_game_id")==n(game,"id")).findFirst();
            String relation=current.map(r->n(r,"id")+"\t"+s(r,"status")).orElse("NULL\tNULL");
            assertTrue(log.contains(n(game,"id")+"\t"+s(game,"status")+"\t"+relation+"\n"));
        }
        for(var room:rooms)assertTrue(log.contains(n(room,"id")+"\t"+s(room,"room_name")+"\t"+s(room,"status")+"\t"+(room.get("current_game_id")==null?"NULL":n(room,"current_game_id"))+"\n"));
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings={"app_user","quest_config"})
    void 必保表额外列被改也必须发现并整体回滚(String table) throws Exception {
        store.jdbc().execute("ALTER TABLE `"+table+"` ADD isolated_extra_note VARCHAR(64) NOT NULL DEFAULT 'PRESERVED'");
        // 显式保留自动时间戳，确保门禁确实发现额外列，而不是依赖旧字段被连带更新。
        store.jdbc().execute("CREATE TRIGGER core9_extra_column_probe BEFORE DELETE ON game_session FOR EACH ROW UPDATE `"+table+"` SET isolated_extra_note='CHANGED',updated_at=updated_at");
        String before=allDigest();assertNotEquals(0,nativeSql("extra-column-"+table,1,false));
        assertTrue(readLog().contains("PROTECTED_OLD_ROWS_UNCHANGED"),()->readLog());assertTrue(readLog().contains("ERROR 3819"),()->readLog());
        assertEquals(before,allDigest());assertEquals(0,n(store.one("SELECT COUNT(*) c FROM `"+table+"` WHERE isolated_extra_note<>'PRESERVED'"),"c"));
    }
    @Test void 后段删除真实报错则客户端退出并回滚所有已删记录() throws Exception {
        store.jdbc().execute("CREATE TRIGGER core9_cleanup_late_failure BEFORE DELETE ON game_session FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='ISOLATED_CORE9_DELETE_FAILURE'");
        String before=allDigest();assertNotEquals(0,nativeSql("late-failure",1,false));assertTrue(readLog().contains("ISOLATED_CORE9_DELETE_FAILURE"),()->readLog());assertEquals(before,allDigest());
    }
    @Test void 配置行数未变但内容被改时摘要门禁拒绝并整体回滚() throws Exception {
        store.jdbc().execute("CREATE TRIGGER core9_cleanup_protection_probe BEFORE DELETE ON game_session FOR EACH ROW UPDATE quest_config SET reward_coins=reward_coins+1 WHERE quest_code='OFFICIAL_QUEST_074'");
        String before=allDigest();assertNotEquals(0,nativeSql("protected-content-failure",1,false));assertTrue(readLog().contains("PROTECTED_OLD_ROWS_UNCHANGED"),()->readLog());assertTrue(readLog().contains("ERROR 3819"),()->readLog());assertEquals(before,allDigest());
    }
    @Test void 目标身份不符则零删除() throws Exception {
        String before=allDigest();assertNotEquals(0,nativeSql("wrong-identity",1,true));assertTrue(readLog().contains("IDENTITY_AND_AUTHORIZATION"));assertTrue(readLog().contains("ERROR 3819"));assertEquals(before,allDigest());
    }
    @Test void 未盘点表存在时拒绝而不是按表名前缀猜测清除() throws Exception {
        store.jdbc().execute("CREATE TABLE cleanup_unreviewed(id BIGINT PRIMARY KEY) ENGINE=InnoDB");store.jdbc().update("INSERT INTO cleanup_unreviewed VALUES(1)");
        String before=allDigest();assertNotEquals(0,nativeSql("unreviewed-table",1,false));assertTrue(readLog().contains("UNKNOWN_TABLE"));assertTrue(readLog().contains("ERROR 3819"));assertEquals(before,allDigest());assertEquals(1,count("cleanup_unreviewed"));
    }
    @Test void 无法证明归属的孤儿记录保留并阻止整批提交() throws Exception {
        store.insert("INSERT INTO game_request_dedup(game_id,player_id,request_id,request_kind,request_hash,status) VALUES(999999999,?,'orphan','ACTION','isolated','COMPLETED')",f.first);
        String before=allDigest();assertNotEquals(0,nativeSql("orphan-ownership",1,false));assertTrue(readLog().contains("OWNERSHIP:game_request_dedup"));assertTrue(readLog().contains("ERROR 3819"));assertEquals(before,allDigest());
    }
    @Test void 非事务保护表也必须在任何删除前拒绝() throws Exception {
        store.jdbc().execute("CREATE TABLE schema_version(id BIGINT PRIMARY KEY,version VARCHAR(64)) ENGINE=MyISAM");store.jdbc().update("INSERT INTO schema_version VALUES(1,'NON_TRANSACTIONAL_PROBE')");
        String before=allDigest();assertNotEquals(0,nativeSql("non-transactional-protected",1,false));assertTrue(readLog().contains("TRANSACTIONAL_PROTECTED_TABLES"));assertTrue(readLog().contains("ERROR 3819"));assertEquals(before,allDigest());
    }
    int nativeSql(String name,int commit,boolean wrong) throws Exception {
        String database=store.jdbc().queryForObject("SELECT DATABASE()",String.class);
        assertTrue(database.matches("es_engine_isolated_[a-zA-Z0-9_]+"));
        assertEquals(33317,store.jdbc().queryForObject("SELECT @@port",Integer.class));
        String uuid=store.jdbc().queryForObject("SELECT @@server_uuid",String.class);
        String preflight=new org.springframework.core.io.ClassPathResource("db/core9_runtime_cleanup_preflight.sql").getContentAsString(StandardCharsets.UTF_8);
        String postcheck=new org.springframework.core.io.ClassPathResource("db/core9_runtime_cleanup_postcheck.sql").getContentAsString(StandardCharsets.UTF_8);
        String input="SET @core9_expected_database='"+(wrong?database+"_wrong":database)+"'; SET @core9_expected_server_uuid='"+uuid+"'; SET @core9_expected_port=33317; SET @core9_writers_stopped=1; SET @core9_all_rooms_are_test=1; SET @core9_commit="+commit+";\n"+preflight+"\n"+sql+"\n"+postcheck;
        var log=evidence.resolve("native-"+name+"-"+database+".log");
        lastNativeLog=log;
        var process=new ProcessBuilder("C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe","--no-defaults","--protocol=TCP","--host=127.0.0.1","--port=33317","--user=root","--default-character-set=utf8mb4","--batch","--skip-reconnect","--database="+database).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        java.io.IOException inputFailure=null;
        try(var output=process.getOutputStream()){output.write(input.getBytes(StandardCharsets.UTF_8));}catch(java.io.IOException stopped){inputFailure=stopped;}
        assertTrue(process.waitFor(120,TimeUnit.SECONDS),"原生隔离SQL执行超时");
        if(inputFailure!=null && process.exitValue()==0)throw inputFailure;
        return process.exitValue();
    }
    void seedOwnedRow(String table) {
        var cols=store.rows("SELECT column_name,column_type,data_type,column_default,is_nullable,extra FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name=? ORDER BY ordinal_position",table);
        var names=new ArrayList<String>();var values=new ArrayList<Object>();
        for(var col:cols){String name=s(col,"column_name"),extra=Objects.toString(col.get("extra"),"");
            if(extra.contains("auto_increment")||extra.contains("GENERATED")||col.get("column_default")!=null||"YES".equals(s(col,"is_nullable")))continue;
            names.add("`"+name+"`");values.add(seedValue(table,name,s(col,"data_type"),s(col,"column_type")));
        }
        store.jdbc().update("INSERT INTO `"+table+"`("+String.join(",",names)+") VALUES("+String.join(",",Collections.nCopies(names.size(),"?"))+")",values.toArray());
    }
    Object seedValue(String table,String column,String type,String columnType) {
        if(column.equals("game_id"))return f.game;
        if(column.equals("player_id")||column.equals("source_player_id")||column.equals("target_player_id"))return f.first;
        if(column.equals("user_id"))return owner;
        if(column.equals("player_quest_id"))return f.instance(f.q38);
        if(column.equals("quest_id"))return f.q38;
        if(column.equals("objective_id"))return n(f.quests.goal(f.game,f.q38),"_copyId");
        if(column.equals("event_id"))return n(store.one("SELECT id FROM game_event_log WHERE game_id=? ORDER BY id LIMIT 1",f.game),"id");
        if(column.equals("partner_id"))return n(store.one("SELECT id FROM partner_config WHERE partner_code='BIG_MAC'"),"id");
        if(column.equals("player_partner_id"))return n(store.one("SELECT id FROM player_partner WHERE game_id=? LIMIT 1",f.game),"id");
        if(column.equals("game_boss_id"))return n(store.one("SELECT id FROM game_boss WHERE game_id=? LIMIT 1",f.game),"id");
        if(column.equals("boss_id"))return n(store.one("SELECT id FROM boss_config ORDER BY id LIMIT 1"),"id");
        if(column.equals("item_id"))return 1003L;
        if(column.equals("source_player_item_id"))return n(store.one("SELECT id FROM player_item WHERE game_id=? LIMIT 1",f.game),"id");
        if(column.equals("cell_id")||column.equals("target_cell_id"))return n(store.player(f.game,f.first),"current_cell_id");
        if(column.equals("map_id"))return 900001L;
        if(type.equals("json"))return "{}";
        if(type.equals("enum"))return columnType.substring(columnType.indexOf('\'')+1,columnType.indexOf('\'',columnType.indexOf('\'')+1));
        if(type.equals("datetime")||type.equals("timestamp"))return LocalDateTime.now();
        if(Set.of("bigint","int","smallint","tinyint","mediumint","decimal","double","float").contains(type))return 1L;
        return "CLEANUP_FIXTURE";
    }
    long count(String table){return n(store.one("SELECT COUNT(*) c FROM `"+table+"`"),"c");}
    Map<String,Long> counts(){var result=new TreeMap<String,Long>();for(String t:runtime)result.put(t,count(t));return result;}
    String protectedDigest() throws Exception{var all=new ArrayList<>(protectedTables);if(!store.rows("SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='schema_version'").isEmpty())all.add("schema_version");return digest(all);}
    String allDigest() throws Exception{return digest(store.rows("SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE() AND table_type='BASE TABLE' ORDER BY table_name").stream().map(t->s(t,"table_name")).toList());}
    String digest(List<String> tables) throws Exception {
        var rows=new TreeMap<String,List<String>>();for(String table:tables)rows.put(table,store.rows("SELECT * FROM `"+table+"`").stream().map(EngineStore::json).sorted().toList());
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json(rows).getBytes(StandardCharsets.UTF_8)));
    }
    void writeEvidence(String file,Object result) throws Exception{Files.writeString(evidence.resolve(file),json(result),StandardCharsets.UTF_8);}
    String readLog(){try{return Files.readString(lastNativeLog,StandardCharsets.UTF_8);}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}}
}
