package com.ariaplume.es.game.engine;

import com.ariaplume.es.game.engine.resource.EngineItemRules;
import com.ariaplume.es.game.engine.attribute.AttributeCalculator;
import com.ariaplume.es.common.exception.BusinessException;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class EngineItemRulesTest {
    Map<String,Object> source(){var c=new LinkedHashMap<String,Object>();c.putAll(Map.of("id",1017,"item_type","CONSUMABLE","deck_type","SHOP","attribute_duration_type","ROUND","attribute_duration_value",2,"buy_price",2,"sell_price",1,"deck_copy_count",2,"purchasable",1,"enabled",1));for(String key:AttributeCalculator.KEYS)c.put("attr_"+key+"_delta",1);return c;}
    @Test void normalizesOnlyAuditedSourceAndKeepsOriginal(){var raw=source();var frozen=EngineItemRules.freezePotion(raw);assertEquals("ROUND",raw.get("attribute_duration_type"));assertEquals("TURN",frozen.get("attribute_duration_type"));EngineItemRules.verifyPotion(frozen);raw.put("effect_config","TEAM_ALL_ATTRIBUTES:+1:DURATION_2_ROUNDS");EngineItemRules.verifyPotion(EngineItemRules.freezePotion(raw));}
    @Test void allMissingAndIncorrectRulesAreExplicitErrors(){var original=source();for(String key:original.keySet()){var bad=new LinkedHashMap<>(original);bad.remove(key);assertThrows(BusinessException.class,()->EngineItemRules.freezePotion(bad),key);}for(Object bad:List.of(1,3,2.5,"2")){var c=source();c.put("attribute_duration_value",bad);assertThrows(BusinessException.class,()->EngineItemRules.freezePotion(c));}}
    @Test void manifestsPreserveOldItemsAndUnknownBatchesAreRejected(){for(String batch:List.of(EngineAdmission.CORE_1,EngineAdmission.CORE_2))assertFalse(((Collection<?>)EngineAdmission.manifest(batch).get("items")).contains(1017L));assertTrue(((Collection<?>)EngineAdmission.manifest().get("items")).contains(1017L));assertThrows(BusinessException.class,()->EngineAdmission.manifest("UNKNOWN"));}
    @Test void independentAttributePayloadsStackAndIgnoreProvenance(){var result=new AttributeCalculator().calculate(Map.of("attr_magic",2),List.of(),List.of(Map.of("attr_magic_delta",2)),List.of(Map.of("magic",1,"source",Map.of("itemId",1017)),Map.of("magic",1)));assertEquals(6,result.highest().get("magic"));}
}
