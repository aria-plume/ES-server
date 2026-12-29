package com.ariaplume.es.game.engine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="ES_ENGINE_V2_MYSQL_URL",matches=".+")
class Core9RuntimeInventoryMySqlTest {
    @Test void 导出隔离实例真实结构和外键供清除清单核对() throws Exception {
        var jdbc=new JdbcTemplate(EngineTestDatabase.create());
        assertEquals(33317,jdbc.queryForObject("SELECT @@port",Integer.class));
        var evidence=new LinkedHashMap<String,Object>();
        evidence.put("database",jdbc.queryForObject("SELECT DATABASE()",String.class));
        evidence.put("tables",jdbc.queryForList("SELECT table_name,engine FROM information_schema.tables WHERE table_schema=DATABASE() AND table_type='BASE TABLE' ORDER BY table_name"));
        evidence.put("columns",jdbc.queryForList("SELECT table_name,column_name,column_type,is_nullable,column_key,extra FROM information_schema.columns WHERE table_schema=DATABASE() ORDER BY table_name,ordinal_position"));
        evidence.put("foreignKeys",jdbc.queryForList("SELECT table_name,column_name,referenced_table_name,referenced_column_name,constraint_name,ordinal_position FROM information_schema.key_column_usage WHERE table_schema=DATABASE() AND referenced_table_name IS NOT NULL ORDER BY table_name,constraint_name,ordinal_position"));
        var path=Path.of(System.getProperty("es.cleanup.evidence","target/core9-cleanup"));
        Files.createDirectories(path);
        Files.writeString(path.resolve("isolated-schema.json"),EngineStore.json(evidence),StandardCharsets.UTF_8);
        assertFalse(((List<?>)evidence.get("foreignKeys")).isEmpty());
    }
}
