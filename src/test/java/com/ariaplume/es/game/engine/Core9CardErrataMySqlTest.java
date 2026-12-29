package com.ariaplume.es.game.engine;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="ES_ENGINE_V2_MYSQL_URL",matches=".+")
class Core9CardErrataMySqlTest {
    JdbcTemplate jdbc;String database;
    static final List<String> TABLES=List.of("app_user","boss_config","character_config","investigation_card_config","investigation_config","item_config","map_cell","map_edge","partner_attribute","partner_config","partner_recruit_condition","partner_skill","quest_config","quest_event_objective_config","quest_point_config","work_config");
    @BeforeEach void isolated()throws Exception{
        var ds=EngineTestDatabase.create();jdbc=new JdbcTemplate(ds);database=jdbc.queryForObject("SELECT DATABASE()",String.class);
        assertTrue(database.matches("es_engine_isolated_[a-f0-9]{32}"));
        jdbc.update("UPDATE map_cell SET interaction_tags=REPLACE(interaction_tags,',PONYVILLE_BUILDING',''),updated_at=updated_at WHERE map_id=1 AND cell_code IN('A2','A6','A7')");
        jdbc.update("UPDATE quest_config SET quest_name='共渡难关',location_text='旧城堡',updated_at=updated_at WHERE quest_code='OFFICIAL_QUEST_018'");
        jdbc.update("UPDATE item_config SET item_name='蹄铁',updated_at=updated_at WHERE id=1018");
    }
    @Test void 原生客户端执行配置增量仅改授权列且重复执行无变化()throws Exception{
        var before=snapshot();var first=run(true);assertEquals(0,first.exit(),first.output());var after=snapshot();assertEquals(expected(before),after);
        var second=run(true);assertEquals(0,second.exit(),second.output());assertEquals(after,snapshot());
        Path dir=Path.of("target/core9-card-errata-native");Files.createDirectories(dir);Files.writeString(dir.resolve("mysql.json"),json(Map.of("database",database,"nativeClient",true,"protectedTables",TABLES.size(),"onlyAuthorizedColumnsChanged",true,"updatedAtPreserved",true,"repeatUnchanged",true)),StandardCharsets.UTF_8);
    }
    @Test void 地点身份冲突在任何配置更新前拒绝()throws Exception{
        jdbc.update("UPDATE map_cell SET cell_name='隔离冲突' WHERE map_id=1 AND cell_code='A6'");var before=snapshot();var result=run(true);
        assertNotEquals(0,result.exit());assertTrue(result.output().contains("CORE9_ERRATA_BUILDING_IDENTITY_CONFLICT"));assertEquals(before,snapshot());
    }
    @Test void 未审批环境拒绝且不改配置()throws Exception{
        var before=snapshot();var result=run(false);assertNotEquals(0,result.exit());assertTrue(result.output().contains("CORE9_ERRATA_ENVIRONMENT_NOT_APPROVED"));assertEquals(before,snapshot());
    }
    record Execution(int exit,String output){}
    Execution run(boolean approved)throws Exception{
        var process=new ProcessBuilder("C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe","--no-defaults","--protocol=TCP","--host=127.0.0.1","--port=33317","--user=root","--default-character-set=utf8mb4","--skip-reconnect","--batch","--database="+database).redirectErrorStream(true).start();
        String sql=Files.readString(Path.of("src/main/resources/db/core9_card_errata_20261206_preflight.sql"),StandardCharsets.UTF_8)+"\nSET @core9_errata_database='"+database+"',@core9_errata_stopped_write="+(approved?1:0)+";\n"+Files.readString(Path.of("src/main/resources/db/core9_card_errata_20261206.sql"),StandardCharsets.UTF_8);
        try(var in=process.getOutputStream()){in.write(sql.getBytes(StandardCharsets.UTF_8));}
        // 先读取有限的只读配置输出，避免原生客户端管道写满后互相等待。
        String output=new String(process.getInputStream().readAllBytes(),StandardCharsets.UTF_8);assertTrue(process.waitFor(30,TimeUnit.SECONDS));return new Execution(process.exitValue(),output);
    }
    Map<String,List<Map<String,Object>>> snapshot(){
        var result=new TreeMap<String,List<Map<String,Object>>>();
        for(String table:TABLES){
            var keys=jdbc.queryForList("SELECT COLUMN_NAME FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME=? AND CONSTRAINT_NAME='PRIMARY' ORDER BY ORDINAL_POSITION",String.class,table);
            assertFalse(keys.isEmpty(),"保护表缺少已核对的主键："+table);
            String order=String.join(",",keys.stream().map(k->"`"+k.replace("`","``")+"`").toList());
            result.put(table,jdbc.queryForList("SELECT * FROM "+table+" ORDER BY "+order).stream().map(TreeMap<String,Object>::new).map(m->(Map<String,Object>)m).toList());
        }
        return result;
    }
    Map<String,List<Map<String,Object>>> expected(Map<String,List<Map<String,Object>>> before){
        var expected=new TreeMap<String,List<Map<String,Object>>>();before.forEach((table,rows)->expected.put(table,rows.stream().map(r->{var row=new TreeMap<>(r);
            if(table.equals("map_cell") && n(row,"map_id")==1 && Set.of("A2","A6","A7").contains(s(row,"cell_code")))row.put("interaction_tags",s(row,"interaction_tags")+",PONYVILLE_BUILDING");
            if(table.equals("quest_config") && "OFFICIAL_QUEST_018".equals(s(row,"quest_code"))){row.put("quest_name","共度难关");row.put("location_text","韵律之树（B22）");}
            if(table.equals("item_config") && n(row,"id")==1018)row.put("item_name","马蹄铁");return (Map<String,Object>)row;
        }).toList()));return expected;
    }
}
