package com.ariaplume.es.game.engine;

import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.quest.vo.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class EngineQuest014ContractTest {
    @Test void only014IsAddedAndOldManifestsKeepOriginalCapabilities(){
        var previous=EngineAdmission.manifest(EngineAdmission.CORE_6);var current=EngineAdmission.manifest();
        var delta=new HashSet<>(EngineAdmission.QUESTS);delta.removeAll(EngineAdmission.questsForBatch(EngineAdmission.CORE_6));assertEquals(Set.of("OFFICIAL_QUEST_014"),delta);
        for(String key:List.of("characters","partners","items","effects","actions","activeDice"))assertEquals(previous.get(key),current.get(key));
        for(String batch:List.of(EngineAdmission.CORE_1,EngineAdmission.CORE_2,EngineAdmission.CORE_3,EngineAdmission.CORE_4,EngineAdmission.CORE_5,EngineAdmission.CORE_6)){assertFalse(EngineAdmission.manifest(batch).containsKey("completeStay"));assertFalse(EngineAdmission.completeStay(Map.of("batch_id",batch,"admission_json",EngineAdmission.manifest(batch))));assertFalse(EngineAdmission.questsForBatch(batch).contains("OFFICIAL_QUEST_014"));}
        assertTrue(EngineAdmission.completeStay(Map.of("batch_id",EngineAdmission.BATCH,"admission_json",current)));assertThrows(BusinessException.class,()->EngineAdmission.completeStay(Map.of("batch_id",EngineAdmission.BATCH,"admission_json",previous)));assertThrows(BusinessException.class,()->EngineAdmission.manifest("CORE_UNKNOWN"));
    }
    @Test void historicalResponsesDoNotGainStayStateOnReplay(){var json=tools.jackson.databind.json.JsonMapper.builder().build();for(Class<?> type:List.of(PlayerQuestVO.class,QuestUpdateVO.class)){var old=json.readValue("{\"questId\":149,\"progress\":1,\"targetCount\":3,\"status\":\"IN_PROGRESS\"}",type);assertFalse(json.writeValueAsString(old).contains("stayState"));}}
    @Test void unsafeOrMissingHttpDataSourcesFailClosed(){assertThrows(IllegalStateException.class,()->EngineTestDatabase.requireIsolated(null));assertThrows(IllegalStateException.class,()->EngineTestDatabase.requireIsolated(new org.springframework.jdbc.datasource.DriverManagerDataSource("jdbc:mysql://127.0.0.1:3306/es","unused","unused")));}
}
