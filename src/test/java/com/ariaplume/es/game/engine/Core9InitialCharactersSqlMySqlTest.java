package com.ariaplume.es.game.engine;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

// 仅验证配置脚本的MySQL事务与保护，不重跑业务双库或整局HTTP。
@EnabledIfEnvironmentVariable(named="ES_ENGINE_V2_MYSQL_URL",matches=".+")
class Core9InitialCharactersSqlMySqlTest {
    final Core9CardErrataMySqlTest helper=new Core9CardErrataMySqlTest();
    @BeforeEach void isolated()throws Exception{helper.jdbc=new JdbcTemplate(EngineTestDatabase.create());helper.database=helper.jdbc.queryForObject("SELECT DATABASE()",String.class);helper.jdbc.update("UPDATE character_config SET skill_text='把判定结果+3（一局两次）',updated_at=updated_at WHERE id=101");helper.jdbc.update("UPDATE character_config SET name='蛋清',skill_text='你前两次使用铁路时免费',updated_at=updated_at WHERE id=106");}
    record Result(int exit,String output){}
    Result run(boolean approved)throws Exception{
        var p=new ProcessBuilder("C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe","--no-defaults","--protocol=TCP","--host=127.0.0.1","--port=33317","--user=root","--default-character-set=utf8mb4","--skip-reconnect","--batch","--database="+helper.database).redirectErrorStream(true).start();
        String sql=Files.readString(Path.of("src/main/resources/db/core9_initial_characters_20261211_preflight.sql"),StandardCharsets.UTF_8)+"\nSET @core9_characters_database='"+helper.database+"',@core9_characters_stopped_write="+(approved?1:0)+";\n"+Files.readString(Path.of("src/main/resources/db/core9_initial_characters_20261211.sql"),StandardCharsets.UTF_8);
        try(var input=p.getOutputStream()){input.write(sql.getBytes(StandardCharsets.UTF_8));}String output=new String(p.getInputStream().readAllBytes(),StandardCharsets.UTF_8);assertTrue(p.waitFor(30,TimeUnit.SECONDS));return new Result(p.exitValue(),output);
    }
    @Test void 仅两角色三字段变化并保留更新时间及所有其他表且重复不变()throws Exception{
        var expected=helper.snapshot();var result=run(true);assertEquals(0,result.exit(),result.output());for(var row:expected.get("character_config")){if(((Number)row.get("id")).longValue()==101)row.put("skill_text","本局两次，已出点待确认时本次最终数值+4；重投清除本轮加成");if(((Number)row.get("id")).longValue()==106){row.put("name","蛋黄");row.put("skill_text","前两次成功使用铁路免金币，每相邻站仍消耗1行动值");}}assertEquals(expected,helper.snapshot());result=run(true);assertEquals(0,result.exit(),result.output());assertEquals(expected,helper.snapshot());
    }
    @Test void 未审批与非预期原文均停止不修改()throws Exception{
        var before=helper.snapshot();var result=run(false);assertNotEquals(0,result.exit());assertTrue(result.output().contains("CORE9_CHARACTERS_ENVIRONMENT_NOT_APPROVED"));assertEquals(before,helper.snapshot());helper.jdbc.execute("DROP PROCEDURE apply_core9_initial_characters_20261211");helper.jdbc.update("UPDATE character_config SET name='冲突' WHERE id=106");before=helper.snapshot();result=run(true);assertNotEquals(0,result.exit());assertTrue(result.output().contains("CORE9_CHARACTERS_TEMPLATE_CONFLICT"));assertEquals(before,helper.snapshot());
    }
}
