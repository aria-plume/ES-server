package com.ariaplume.es.game.engine;

import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.quest.vo.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class EngineQuest014ContractTest {
    @Test void formalStayCapabilityIsRequired(){var m=EngineAdmission.manifest();assertTrue(EngineAdmission.completeStay(Map.of("batch_id",EngineAdmission.BATCH,"admission_json",m)));var damaged=new HashMap<>(m);damaged.remove("completeStay");assertThrows(BusinessException.class,()->EngineAdmission.completeStay(Map.of("batch_id",EngineAdmission.BATCH,"admission_json",damaged)));}
    @Test void historicalResponsesDoNotGainStayStateOnReplay(){var json=tools.jackson.databind.json.JsonMapper.builder().build();for(Class<?> type:List.of(PlayerQuestVO.class,QuestUpdateVO.class)){var old=json.readValue("{\"questId\":149,\"progress\":1,\"targetCount\":3,\"status\":\"IN_PROGRESS\"}",type);assertFalse(json.writeValueAsString(old).contains("stayState"));}}
    @Test void unsafeOrMissingHttpDataSourcesFailClosed(){assertThrows(IllegalStateException.class,()->EngineTestDatabase.requireIsolated(null));assertThrows(IllegalStateException.class,()->EngineTestDatabase.requireIsolated(new org.springframework.jdbc.datasource.DriverManagerDataSource("jdbc:mysql://127.0.0.1:3306/es","unused","unused")));}
}
