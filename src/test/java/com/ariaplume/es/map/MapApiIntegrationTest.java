package com.ariaplume.es.map;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class MapApiIntegrationTest {

    // 地图断言仍使用原数据契约，禁止全量测试隐式连接运行库。
    @org.springframework.boot.test.context.TestConfiguration
    static class Database {
        @org.springframework.context.annotation.Bean
        @org.springframework.context.annotation.Primary
        javax.sql.DataSource isolatedMapDataSource() throws Exception {
            return com.ariaplume.es.game.engine.EngineTestDatabase.create();
        }
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void mainMapReturnsCompleteFormalMap() throws Exception {
        JsonNode root = getJson("/api/v1/maps/main");
        assertEquals(1, root.path("code").asInt());
        JsonNode data = root.path("data");
        assertEquals(1L, data.path("mapId").asLong());
        assertEquals(138, data.path("cells").size());
        assertEquals(385, data.path("edges").size());

        Map<String, JsonNode> cellsByCode = new HashMap<>();
        Set<Long> cellIds = new HashSet<>();
        Set<String> coordinates = new HashSet<>();
        for (JsonNode cell : data.path("cells")) {
            long cellId = cell.path("cellId").asLong();
            String code = cell.path("cellCode").asText();
            assertTrue(cellIds.add(cellId));
            assertFalse(cell.path("q").isNull());
            assertFalse(cell.path("r").isNull());
            assertTrue(coordinates.add(cell.path("q").asInt() + "," + cell.path("r").asInt()));
            assertEquals(code.substring(0, 1), cell.path("boardCode").asText());
            assertTrue(cell.path("interactionTags").isArray());
            assertNotNull(cell.path("cellNameText").textValue());
            assertFalse(cellsByCode.containsKey(code));
            cellsByCode.put(code, cell);
        }
        assertFalse(cellsByCode.containsKey("B34"));
        assertCoordinate(cellsByCode, "A10", 1, 5);
        assertCoordinate(cellsByCode, "B24", -6, 10);
        assertCoordinate(cellsByCode, "I1", -6, 11);
        assertCoordinate(cellsByCode, "I4", -3, 11);
        assertCoordinate(cellsByCode, "I5", -6, 12);
        assertCoordinate(cellsByCode, "I7", -4, 12);

        int gapCount = 0;
        Set<String> edgePairs = new HashSet<>();
        for (JsonNode edge : data.path("edges")) {
            long from = edge.path("fromCellId").asLong();
            long to = edge.path("toCellId").asLong();
            assertTrue(cellIds.contains(from));
            assertTrue(cellIds.contains(to));
            assertFalse(from == to);
            assertTrue(edgePairs.add(Math.min(from, to) + ":" + Math.max(from, to)));
            assertNotNull(edge.path("edgeTypeText").textValue());
            if ("GAP".equals(edge.path("edgeType").asText())) {
                gapCount++;
            }
        }
        assertEquals(98, gapCount);
    }

    @Test
    void gameMapRequiresAuthenticationBeforeResolvingGame() throws Exception {
        JsonNode root = getJson("/api/v1/games/9223372036854775807/map");
        assertEquals(0, root.path("code").asInt());
        assertEquals("AUTH_REQUIRED", root.path("errorCode").asText());
    }

    private JsonNode getJson(String path) throws Exception {
        String body = mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(body);
    }

    private void assertCoordinate(Map<String, JsonNode> cellsByCode, String code, int q, int r) {
        JsonNode cell = cellsByCode.get(code);
        assertNotNull(cell);
        assertEquals(q, cell.path("q").asInt());
        assertEquals(r, cell.path("r").asInt());
    }
}
