package com.ariaplume.es.game.engine;

import org.h2.jdbcx.JdbcDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.core.io.ClassPathResource;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

// 只导入配置模板，不包含账号或运行数据；MySQL 必须显式指定经过核定的隔离实例。
public final class EngineTestDatabase {
    private EngineTestDatabase() { }
    public static DataSource create() throws Exception {
        String url=System.getenv("ES_ENGINE_V2_MYSQL_URL");boolean mysql=url!=null && !url.isBlank();DataSource ds;
        if(mysql) {
            if(!url.matches("jdbc:mysql://127\\.0\\.0\\.1:33317/es_engine_isolated_[a-zA-Z0-9_]+(?:\\?.*)?"))throw new IllegalStateException("拒绝非核定隔离 MySQL 地址");
            var admin=new JdbcTemplate(new DriverManagerDataSource(url,"root",""));
            if(admin.queryForObject("SELECT @@port",Integer.class)!=33317 || !"InnoDB".equalsIgnoreCase(admin.queryForObject("SELECT @@default_storage_engine",String.class)))throw new IllegalStateException("隔离实例身份不符");
            String database="es_engine_isolated_"+UUID.randomUUID().toString().replace("-","");
            admin.execute("CREATE DATABASE "+database+" CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            url=url.replaceFirst("/es_engine_isolated_[a-zA-Z0-9_]+","/"+database);
            System.out.println("新引擎验证隔离库：127.0.0.1:33317/"+database);
            ds=new DriverManagerDataSource(url,"root","");
        } else {
            var h2=new JdbcDataSource();h2.setURL("jdbc:h2:mem:engine_"+UUID.randomUUID()+";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000");ds=h2;
        }
        initialize(requireIsolated(ds),mysql);return ds;
    }
    public static DataSource requireIsolated(DataSource source) {
        if(source==null)throw new IllegalStateException("未显式配置隔离数据源");
        String url=source instanceof JdbcDataSource h2?h2.getURL():source instanceof DriverManagerDataSource jdbc?jdbc.getUrl():null;
        if(url==null || !(url.startsWith("jdbc:h2:mem:") || url.matches("jdbc:mysql://127\\.0\\.0\\.1:33317/es_engine_isolated_[a-zA-Z0-9_]+(?:\\?.*)?")))throw new IllegalStateException("拒绝未知或非隔离数据源，禁止回退application数据库");
        return source;
    }
    public static void initialize(DataSource ds,boolean mysql) throws Exception {
        var jdbc=new JdbcTemplate(ds);
        var ddl=Pattern.compile("CREATE TABLE `[^`]+` \\([\\s\\S]*?\\) ENGINE=[^;]+;").matcher(read("engine-v2/source-schema.sql"));
        var foreign=new ArrayList<String>();
        while(ddl.find()) {
            String statement=ddl.group();String table=statement.substring("CREATE TABLE `".length(),statement.indexOf('`',"CREATE TABLE `".length()));
            // 与本游戏无关的授权工具表不进入夹具。
            if(Set.of("activation_code","activation_session").contains(table))continue;
            var lines=new ArrayList<String>();
            for(String line:statement.split("\n")) {
                if(line.stripLeading().startsWith("CONSTRAINT ")){foreign.add("ALTER TABLE `"+table+"` ADD "+line.strip().replaceAll(",$",""));continue;}
                lines.add(line);
            }
            statement=String.join("\n",lines).replaceAll(",\\s*\\) ENGINE",") ENGINE");
            if(!mysql)statement=h2(statement);
            jdbc.execute(statement);
        }
        for(String constraint:foreign)jdbc.execute(constraint);
        for(String line:read("engine-v2/source-templates.sql").split("\n"))if(line.startsWith("INSERT INTO"))jdbc.execute(mysql?line:literalForH2(line));
        // 隔离夹具显式应用既有兼容迁移的结构结果，不执行带运行数据处置的脚本。
        jdbc.execute("ALTER TABLE game_session DROP "+(mysql?"FOREIGN KEY":"CONSTRAINT")+" fk_game_session_room");
        jdbc.execute("ALTER TABLE game_player DROP "+(mysql?"FOREIGN KEY":"CONSTRAINT")+" fk_game_player_room_member");
        jdbc.execute("ALTER TABLE game_session MODIFY room_id BIGINT NULL");
        jdbc.execute("ALTER TABLE game_player MODIFY room_member_id BIGINT NULL");
        jdbc.execute("ALTER TABLE room ADD character_selection_deadline TIMESTAMP NULL");
        jdbc.execute("ALTER TABLE room_member ADD CONSTRAINT uk_room_member_character UNIQUE(room_id,selected_character_id)");
        jdbc.execute("ALTER TABLE pending_game_check ADD quest_resolution VARCHAR(32) NULL");
        jdbc.execute("ALTER TABLE pending_game_check ADD settlement_operation_id VARCHAR(64) NULL");
        for(String column:List.of("operation_id VARCHAR(64)","actor_user_id BIGINT","action_type VARCHAR(64)","object_type VARCHAR(64)","object_id BIGINT","object_code VARCHAR(128)","result_type VARCHAR(64)","change_type VARCHAR(64)","change_amount INT","event_sequence INT DEFAULT 1 NOT NULL","origin VARCHAR(16) DEFAULT 'SYSTEM' NOT NULL"))jdbc.execute("ALTER TABLE game_event_log ADD "+column);
        var eventDdl=Pattern.compile("CREATE TABLE IF NOT EXISTS `[\\s\\S]*?\\) ENGINE=[^;]+;").matcher(read("db/event_driven_quest_phase1.sql"));
        while(eventDdl.find())jdbc.execute(mysql?eventDdl.group():h2(eventDdl.group()));
        for(String statement:read("db/game_engine_v2.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(mysql?statement:h2(statement));
        for(String statement:read("db/game_engine_v2_test_map.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(statement);
        for(String statement:read("db/game_engine_v2_052_test_map.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(statement);
        for(String statement:read("db/core1_connection_leases.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank() && !statement.stripLeading().startsWith("UPDATE game_player_runtime"))jdbc.execute(mysql?statement:h2(statement));
        for(String statement:read("db/event_v2_active_dice.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(mysql?statement:h2(statement));
        for(String statement:read("db/event_v2_multi_objectives.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(mysql?statement:h2(statement));
        for(String statement:read("db/game_engine_v2_049_test_map.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(statement);
        for(String statement:read("db/event_v2_quest014_stay.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(mysql?statement:h2(statement));
    }
    private static String h2(String sql) {
        return sql.replaceAll("(?i) ENGINE=[^;]+","").replaceAll("(?i) COLLATE [a-z0-9_]+","")
                .replaceAll("(?i) CHARACTER SET [a-z0-9_]+","").replaceAll("(?i) ON UPDATE CURRENT_TIMESTAMP","")
                .replace("_utf8mb4","").replace(" STORED","").replaceAll("(?i)\\bJSON\\b","CLOB");
    }
    // 只用于构造升级前旧局的隔离夹具，不能在生产查询中补牌或改写manifest。
    public static void retainQuestBatch(EngineStore store,long game,String batch) {
        for(var row:store.configs(game,com.ariaplume.es.game.engine.resource.ResourceKind.QUEST,true)) {
            if(EngineAdmission.questsForBatch(batch).contains(EngineStore.s(row,"quest_code")))continue;
            long id=EngineStore.n(row,"id");
            store.jdbc().update("DELETE FROM player_quest_offer WHERE game_id=? AND quest_id=?",game,id);
            store.jdbc().update("DELETE FROM game_quest_deck WHERE game_id=? AND quest_id=?",game,id);
            store.jdbc().update("DELETE FROM game_copy_quest_objective WHERE game_id=? AND (source_id=? OR parent_copy_id IN(SELECT id FROM game_copy_quest WHERE game_id=? AND source_id=?))",game,-id,game,id);
            store.jdbc().update("UPDATE game_copy_quest SET admitted=0 WHERE game_id=? AND source_id=?",game,id);
        }
    }
    private static String literalForH2(String sql) {
        // mysqldump 的反斜杠转义仅用于生成的测试夹具，不参与任何游戏规则解析。
        var result=new StringBuilder();
        for(int i=0;i<sql.length();i++) {
            char c=sql.charAt(i);
            if(c=='\\' && i+1<sql.length()) {char next=sql.charAt(++i);result.append(switch(next){case '\''->"''";case 'n'->"\n";case 'r'->"\r";case 't'->"\t";case '0'->"";default->String.valueOf(next);});}
            else result.append(c);
        }
        return result.toString();
    }
    private static String read(String name) throws Exception {try(var in=new ClassPathResource(name).getInputStream()){return new String(in.readAllBytes(),StandardCharsets.UTF_8);}}
}
