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
            if(admin.queryForObject("SELECT @@port",Integer.class)!=33317 || !admin.queryForObject("SELECT @@datadir",String.class).replace('\\','/').toLowerCase(Locale.ROOT).startsWith("d:/es/target/isolated-mysql-") || !"InnoDB".equalsIgnoreCase(admin.queryForObject("SELECT @@default_storage_engine",String.class)))throw new IllegalStateException("隔离实例身份不符");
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
        for(String statement:read("db/game_public_operation.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(mysql?statement:h2(statement));
        for(String statement:read("db/event_v2_multi_objectives.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(mysql?statement:h2(statement));
        for(String statement:read("db/game_engine_v2_049_test_map.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(statement);
        for(String statement:read("db/game_engine_v2_public_shop_test_map.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(statement);
        // 仅纠正隔离旧夹具的铁路别名；不改公共种子文件或正式地图配置。
        jdbc.update("UPDATE map_edge SET edge_type='STATION_ROUTE' WHERE map_id=900001 AND edge_type='RAILWAY'");
        for(String statement:read("db/event_v2_quest014_stay.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(mysql?statement:h2(statement));
        for(String statement:read("db/event_v2_deck_lifecycle.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(mysql?statement:h2(statement));
        for(String statement:read("db/event_v2_public_shop.sql").replaceAll("(?m)^--.*$","").split(";"))if(!statement.isBlank())jdbc.execute(mysql?statement:h2(statement));
        if(mysql)for(String statement:read("db/event_v2_quest_submission.sql").replaceAll("(?m)^--.*$","").split(";")){if(!statement.isBlank())jdbc.execute(statement);}
        else {
            // H2不支持MySQL多子句ALTER；仅映射同等结构，真实DDL仍由隔离MySQL验证。
            jdbc.execute("ALTER TABLE player_quest DROP INDEX uk_quest_active_instance");
            jdbc.execute("ALTER TABLE player_quest MODIFY active_quest_id BIGINT GENERATED ALWAYS AS (CASE WHEN status IN('IN_PROGRESS','READY_TO_SETTLE','READY_TO_SUBMIT') THEN quest_id ELSE NULL END)");
            jdbc.execute("ALTER TABLE player_quest ADD UNIQUE KEY uk_quest_active_instance(game_id,player_id,active_quest_id)");
        }
        if(mysql){
            String sql=read("db/event_v2_public_map.sql");
            jdbc.execute(sql.substring(sql.indexOf("CREATE PROCEDURE"),sql.indexOf("END$$")+3));
            try{jdbc.execute("CALL migrate_public_map_runtime()");}finally{jdbc.execute("DROP PROCEDURE migrate_public_map_runtime");}
        }else{
            jdbc.execute("ALTER TABLE game_cell_runtime DROP CONSTRAINT fk_cell_runtime_copy");
            jdbc.execute("ALTER TABLE game_cell_runtime ADD CONSTRAINT fk_cell_runtime_game FOREIGN KEY(game_id) REFERENCES game_session(id)");
            jdbc.execute("ALTER TABLE game_cell_runtime ADD CONSTRAINT fk_cell_runtime_public_cell FOREIGN KEY(cell_id) REFERENCES map_cell(id)");
        }
    }
    private static String h2(String sql) {
        return sql.replaceAll("(?i) ENGINE=[^;]+","").replaceAll("(?i) COLLATE [a-z0-9_]+","")
                .replaceAll("(?i) CHARACTER SET [a-z0-9_]+","").replaceAll("(?i) ON UPDATE CURRENT_TIMESTAMP","")
                .replace("_utf8mb4","").replace(" STORED","").replace(" VIRTUAL","").replaceAll("(?i)\\bJSON\\b","CLOB");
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
    // 仅隔离服务测试在接取前确定任务板；运行接口不得调用或改写已有玩家进度。
    public static void offerFixture(EngineStore store,com.ariaplume.es.game.engine.resource.EngineDecks decks,long game,long quest){
        orderQuestFixture(store,decks,game,List.of(quest));
    }
    public static void orderQuestCodes(EngineStore store,com.ariaplume.es.game.engine.resource.EngineDecks decks,long game,List<String> codes){orderQuestFixture(store,decks,game,codes.stream().map(code->EngineStore.n(store.one("SELECT source_id FROM game_copy_quest WHERE game_id=? AND logical_code=?",game,code),"source_id")).toList());}
    private static void orderQuestFixture(EngineStore store,com.ariaplume.es.game.engine.resource.EngineDecks decks,long game,List<Long> quests){
        store.jdbc().update("DELETE FROM player_quest_offer WHERE game_id=?",game);
        store.jdbc().update("UPDATE game_quest_deck SET status='DECK',deck_position=NULL WHERE game_id=? AND status IN('DECK','OFFER')",game);
        if(decks.unified(game))store.jdbc().update("UPDATE game_quest_deck SET owner_player_id=NULL,player_quest_id=NULL WHERE game_id=? AND status='DECK'",game);
        var cards=new ArrayList<>(store.rows("SELECT id,quest_id FROM game_quest_deck WHERE game_id=? AND status='DECK' ORDER BY id",game));
        cards.sort(Comparator.comparingInt(c->{int index=quests.indexOf(EngineStore.n(c,"quest_id"));return index<0?quests.size():index;}));
        for(int i=0;i<cards.size();i++)store.changed("UPDATE game_quest_deck SET deck_position=? WHERE id=? AND game_id=?",i,EngineStore.n(cards.get(i),"id"),game);
        decks.replenishQuests(game);
    }
    // 仅在独立HTTP服务器初始化时确定货架；不调价格、费用、金币或运行进度。
    static void orderPartners(EngineStore store,long game,String... first) {
        var order=java.util.Arrays.asList(first);
        var cards=store.rows("""
                SELECT c.id,p.logical_code FROM game_partner_card c
                JOIN game_copy_partner p ON p.game_id=c.game_id AND p.source_id=c.partner_id
                WHERE c.game_id=? AND c.card_status='DECK' ORDER BY c.deck_position,c.id
                """,game).stream().sorted(java.util.Comparator.comparingInt(row->{
                    int i=order.indexOf(EngineStore.s(row,"logical_code"));return i<0?order.size():i;
                })).toList();
        store.jdbc().update("UPDATE game_partner_card SET deck_position=NULL WHERE game_id=? AND card_status='DECK'",game);
        int pos=0;
        for(var card:cards)store.changed("UPDATE game_partner_card SET deck_position=? WHERE game_id=? AND id=?",++pos,game,EngineStore.n(card,"id"));
    }
    public static void shopFixture(EngineStore store,long game,List<Long> items){
        if(com.ariaplume.es.history.service.GameOperationEventScope.current()==null || !"INITIALIZE".equals(com.ariaplume.es.history.service.GameOperationEventScope.current().actionType()))throw new IllegalStateException("货架夹具只能在初始化中使用");
        store.jdbc().update("DELETE FROM shop_shelf WHERE game_id=?",game);
        store.jdbc().update("UPDATE game_item_card SET card_status='DECK',shop_shelf_id=NULL,owner_player_id=NULL,deck_position=NULL WHERE game_id=? AND card_status IN('SHELF','DECK')",game);
        Long cell=com.ariaplume.es.game.engine.EngineAdmission.publicShop(store.state(game))?null:90000102L;
        int slot=0;for(long item:items){long card=EngineStore.n(store.one("SELECT id FROM game_item_card WHERE game_id=? AND item_id=? AND card_status='DECK' ORDER BY id LIMIT 1",game,item),"id");long shelf=store.insert("INSERT INTO shop_shelf(game_id,cell_id,slot_no,item_id,item_card_id) VALUES(?,?,?,?,?)",game,cell,++slot,item,card);store.changed("UPDATE game_item_card SET card_status='SHELF',shop_shelf_id=? WHERE game_id=? AND id=?",shelf,game,card);}
        var deck=store.rows("SELECT id FROM game_item_card WHERE game_id=? AND card_status='DECK' ORDER BY id",game);for(int i=0;i<deck.size();i++)store.changed("UPDATE game_item_card SET deck_position=? WHERE game_id=? AND id=?",i,game,EngineStore.n(deck.get(i),"id"));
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
