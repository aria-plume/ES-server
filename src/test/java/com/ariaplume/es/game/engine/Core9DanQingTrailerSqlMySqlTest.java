package com.ariaplume.es.game.engine;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

// 只验两行配置增量，不启动业务HTTP，不执行全量或双库大回归。
@EnabledIfEnvironmentVariable(named="ES_ENGINE_V2_MYSQL_URL",matches=".+")
class Core9DanQingTrailerSqlMySqlTest {
    final Core9CardErrataMySqlTest helper=new Core9CardErrataMySqlTest();
    @BeforeEach void isolated()throws Exception{helper.jdbc=new JdbcTemplate(EngineTestDatabase.create());helper.database=helper.jdbc.queryForObject("SELECT DATABASE()",String.class);helper.jdbc.update("UPDATE character_config SET attr_strength=2,updated_at=updated_at WHERE id=110");helper.jdbc.update("UPDATE item_config SET description=REPLACE(description,'负重+2','负重+1'),updated_at=updated_at WHERE id=1015");}
    record Result(int exit,String output){}
    Result run(boolean approved)throws Exception{
        var p=new ProcessBuilder("C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe","--no-defaults","--protocol=TCP","--host=127.0.0.1","--port=33317","--user=root","--default-character-set=utf8mb4","--skip-reconnect","--batch","--database="+helper.database).redirectErrorStream(true).start();
        String sql=Files.readString(Path.of("src/main/resources/db/core9_danqing_trailer_20261210_preflight.sql"),StandardCharsets.UTF_8)+"\nSET @core9_numeric_database='"+helper.database+"',@core9_numeric_stopped_write="+(approved?1:0)+";\n"+Files.readString(Path.of("src/main/resources/db/core9_danqing_trailer_20261210.sql"),StandardCharsets.UTF_8);
        try(var input=p.getOutputStream()){input.write(sql.getBytes(StandardCharsets.UTF_8));}String output=new String(p.getInputStream().readAllBytes(),StandardCharsets.UTF_8);assertTrue(p.waitFor(30,TimeUnit.SECONDS));return new Result(p.exitValue(),output);
    }
    @Test void 原生SQL只改指定两列并保留所有其他字段且可重复()throws Exception{
        var before=helper.snapshot();var result=run(true);assertEquals(0,result.exit(),result.output());var after=helper.snapshot();for(var row:before.get("character_config"))if(((Number)row.get("id")).longValue()==110)row.put("attr_strength",1);for(var row:before.get("item_config"))if(((Number)row.get("id")).longValue()==1015)row.put("description",row.get("description").toString().replace("负重+1","负重+2"));assertEquals(before,after,"16张保护表全部字段仅允许两列变化，包括updated_at必须保留");result=run(true);assertEquals(0,result.exit(),result.output());assertEquals(after,helper.snapshot());
    }
    @Test void 未审批或原值异常不得修改任一目标()throws Exception{
        var before=helper.snapshot();var rejected=run(false);assertNotEquals(0,rejected.exit());assertTrue(rejected.output().contains("CORE9_NUMERIC_ENVIRONMENT_NOT_APPROVED"));assertEquals(before,helper.snapshot());helper.jdbc.execute("DROP PROCEDURE apply_core9_numeric_20261210");helper.jdbc.update("UPDATE character_config SET attr_strength=9 WHERE id=110");before=helper.snapshot();rejected=run(true);assertNotEquals(0,rejected.exit());assertTrue(rejected.output().contains("CORE9_NUMERIC_DAN_QING_CONFLICT"));assertEquals(before,helper.snapshot());
    }
}
