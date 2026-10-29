package com.ariaplume.es.game.engine;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import static org.junit.jupiter.api.Assertions.*;

class EngineQuest049ContractTest {
    @Test void unsafeOrMissingDataSourcesAreRejectedBeforeAnyConnection(){assertThrows(IllegalStateException.class,()->EngineTestDatabase.requireIsolated(null));assertThrows(IllegalStateException.class,()->EngineTestDatabase.requireIsolated(new DriverManagerDataSource("jdbc:mysql://127.0.0.1:3306/es","unused","unused")));var file=new org.h2.jdbcx.JdbcDataSource();file.setURL("jdbc:h2:file:./unsafe");assertThrows(IllegalStateException.class,()->EngineTestDatabase.requireIsolated(file));}
    @Test void oldResponseWithoutAttributeChoicesDoesNotGainNewField(){var mapper=tools.jackson.databind.json.JsonMapper.builder().build();var old=mapper.readValue("{\"questId\":138,\"progress\":1,\"targetCount\":3,\"status\":\"IN_PROGRESS\"}",QuestUpdateVO.class);assertNull(old.getCheckAttributes());assertFalse(mapper.writeValueAsString(old).contains("checkAttributes"));}
    @Test void allOlderBatchManifestsRetainTheirOriginalQuestCountsAndDiceCapabilities(){assertEquals(19,EngineAdmission.questsForBatch(EngineAdmission.CORE_1).size());for(String batch:java.util.List.of(EngineAdmission.CORE_2,EngineAdmission.CORE_3,EngineAdmission.CORE_4))assertEquals(20,EngineAdmission.questsForBatch(batch).size());assertEquals(22,EngineAdmission.questsForBatch(EngineAdmission.CORE_5).size());assertEquals(23,EngineAdmission.questsForBatch(EngineAdmission.CORE_6).size());assertEquals(24,EngineAdmission.QUESTS.size());assertTrue(EngineAdmission.manifest(EngineAdmission.CORE_4).containsKey("activeDice"));assertTrue(EngineAdmission.manifest(EngineAdmission.CORE_5).containsKey("activeDice"));assertFalse(EngineAdmission.manifest(EngineAdmission.CORE_3).containsKey("activeDice"));}
}
