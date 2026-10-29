package com.ariaplume.es.quest.event;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestEventObjectiveMapperXmlTest {

    @Test
    void 精确配置查询通过真实MapperXml绑定目标序号和目标量() throws Exception {
        String resource = "mapper/quest/QuestEventObjectiveMapper.xml";
        Configuration configuration = new Configuration();
        try (InputStream input = Thread.currentThread().getContextClassLoader().getResourceAsStream(resource)) {
            assertTrue(input != null, "Mapper XML 必须存在");
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }

        MappedStatement statement = configuration.getMappedStatement(
                QuestEventObjectiveMapper.class.getName() + ".countExactEnabledConfig");
        BoundSql boundSql = statement.getBoundSql(Map.of(
                "questCode", "OFFICIAL_QUEST_052",
                "objectiveNo", 1,
                "eventType", "COINS_SPENT",
                "resultType", "SUCCESS",
                "cellTag", "CRYSTAL_MARKET",
                "objectType", "SHOP_ITEM",
                "objectCode", "",
                "targetCount", 5
        ));
        String sql = boundSql.getSql().replaceAll("\\s+", " ").trim();
        List<String> properties = boundSql.getParameterMappings().stream()
                .map(ParameterMapping::getProperty)
                .toList();

        assertTrue(sql.contains("qeo.objective_no=?"));
        assertTrue(sql.contains("qeo.target_count=?"));
        assertEquals(List.of(
                "questCode", "objectiveNo", "eventType", "resultType", "cellTag",
                "objectType", "objectCode", "targetCount"
        ), properties);
    }
}
