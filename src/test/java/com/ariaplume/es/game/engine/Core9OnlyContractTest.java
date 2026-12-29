package com.ariaplume.es.game.engine;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class Core9OnlyContractTest {
    @Test void 正式集合独立且精确不扩大或丢失(){
        assertEquals(Set.of("CORE_9_PUBLIC_SHOP"),EngineAdmission.SUPPORTED_BATCHES);
        assertEquals(Set.of("INITIAL_HONG_FANG","INITIAL_EQUATIONS","INITIAL_YE_LING","INITIAL_DAN_QING","INITIAL_CHANCE_DICE","INITIAL_BIG_BRIAN","INITIAL_ORANGE_FEATHER","INITIAL_XUN_YU","INITIAL_EGG_WHITE","INITIAL_TURBID_STAR"),EngineAdmission.CHARACTERS);
        assertEquals(Set.of("PRINCESS_LUNA","BIG_MAC","SWEETIE_BELLE","LYRA","CHEESE_SANDWICH","SCOOTALOO"),EngineAdmission.PARTNERS);
        assertEquals(Set.of(1003L,1004L,1005L,1007L,1008L,1009L,1010L,1011L,1012L,1013L,1014L,1015L,1016L,1017L,1018L,1020L,1023L,1025L,1027L,1030L,1031L),EngineAdmission.ITEMS);
        assertEquals(Set.of("006","007","010","013","014","015","016","017","018","021","022","023","025","026","038","042","045","046","047","049","050","051","052","066"),
                EngineAdmission.QUESTS.stream().map(q->q.substring("OFFICIAL_QUEST_".length())).collect(java.util.stream.Collectors.toSet()));
        var manifest=EngineAdmission.manifest();var state=Map.<String,Object>of("batch_id",EngineAdmission.BATCH,"admission_json",manifest);
        assertTrue(EngineAdmission.activeDice(state));assertTrue(EngineAdmission.completeStay(state));assertTrue(EngineAdmission.deckLifecycle(state));assertTrue(EngineAdmission.publicShop(state));assertTrue(EngineAdmission.partnerRecruitment(state));assertTrue(EngineAdmission.serverDice(state));
        assertTrue(EngineAdmission.ACTIONS.containsAll(Set.of("SUBMIT_QUEST","USE_RAILWAY","DISMISS_PARTNER")));
        for(var kind:List.of(ResourceKind.BOSS,ResourceKind.TREASURE,ResourceKind.INVESTIGATION))assertFalse(new EngineAdmission().admitted(kind,Map.of("enabled",1)));
    }
    @ParameterizedTest @ValueSource(strings={"CORE_1","CORE_2_QUEST_052","CORE_3_ITEM_1017","CORE_4_ACTIVE_DICE_SWEETIE","CORE_5_QUESTS_038_042","CORE_6_QUEST_049","CORE_7_QUEST_014","CORE_8_DECK_LIFECYCLE","UNKNOWN"})
    void 停用批次只明确拒绝不回退或升级(String batch){
        assertEquals(ErrorCode.GAME_ENGINE_INCOMPATIBLE,assertThrows(BusinessException.class,()->EngineAdmission.manifest(batch)).getErrorCode());
        assertThrows(BusinessException.class,()->EngineAdmission.itemsForBatch(batch));assertThrows(BusinessException.class,()->EngineAdmission.partnersForBatch(batch));assertThrows(BusinessException.class,()->EngineAdmission.questsForBatch(batch));
        var state=Map.<String,Object>of("batch_id",batch,"admission_json",EngineAdmission.manifest());
        assertThrows(BusinessException.class,()->new EngineAdmission().action("WORK",state));
    }
}
