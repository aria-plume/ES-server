package com.ariaplume.es.game.engine;

import com.ariaplume.es.game.engine.attribute.AttributeCalculator;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AttributeCalculatorTest {
    @Test void maximumThenEquipmentThenSetAndDebuffWithoutMutatingInputs() {
        var character=Map.<String,Object>of("attr_magic",2,"attr_speed",2,"attr_mind",3);
        var partner=Map.<String,Object>of("attr_magic",5,"attr_speed",4,"attr_mind",1);
        var equipment=Map.<String,Object>of("attr_magic_delta",2,"attr_mind_delta",1);
        var result=new AttributeCalculator().calculate(character,List.of(partner),List.of(equipment),List.of(Map.of("speed",-1),Map.of("set_charm",6)));
        assertEquals(7,result.highest().get("magic"));assertEquals(3,result.highest().get("speed"));assertEquals(6,result.highest().get("charm"));assertEquals(4,result.highest().get("mind"));assertEquals(2,result.lowestMind());
        assertEquals(2,character.get("attr_magic"));assertThrows(UnsupportedOperationException.class,()->result.highest().put("magic",99));
    }
    @Test void repeatedCalculationDoesNotAccumulateOrRestoreActionResources() {
        var base=Map.<String,Object>of("attr_strength",3,"attr_social",2,"attr_mind",2);
        var calculator=new AttributeCalculator();var first=calculator.calculate(base,List.of(),List.of(Map.of("attr_strength_delta",2)),List.of(Map.of("social",1)));
        assertEquals(first,calculator.calculate(base,List.of(),List.of(Map.of("attr_strength_delta",2)),List.of(Map.of("social",1))));assertEquals(5,first.highest().get("strength"));assertEquals(3,first.highest().get("social"));
    }
    @Test void currentBatchHasEnoughSimplePrestigeAndNoUnimplementedOpening() {
        assertFalse(EngineAdmission.ACTIONS.contains("INVESTIGATE"));assertFalse(EngineAdmission.ACTIONS.contains("RESOLVE_INVESTIGATION_CARD"));assertFalse(EngineAdmission.CHARACTERS.contains("INITIAL_TWILIGHT"));assertEquals(24,EngineAdmission.QUESTS.size());assertEquals(23,EngineAdmission.questsForBatch(EngineAdmission.CORE_6).size());assertEquals(22,EngineAdmission.questsForBatch(EngineAdmission.CORE_5).size());assertEquals(20,EngineAdmission.questsForBatch(EngineAdmission.CORE_4).size());
        assertEquals(19,EngineAdmission.CORE_1_QUESTS.size());assertFalse(EngineAdmission.CORE_1_QUESTS.contains("OFFICIAL_QUEST_052"));
        assertTrue(EngineAdmission.EFFECTS.contains("BOND_LUNA_CELESTIA_MATCH_HIGHEST_PRESTIGE"));assertFalse(EngineAdmission.PARTNERS.contains("PRINCESS_CELESTIA"));
    }
}
