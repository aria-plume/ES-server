package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.game.engine.EngineAdmission;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 只规范化本批甜贝儿的已核定规则，来源配置及关闭依赖仍完整保存在副本。
public final class EngineSweetieRules {
    public static final String LEGACY = "SWEETIE_BELLE_FREE_REROLL_ON_FAILED_CHECK";
    public static final String BOND = "BOND_CMC_GAIN_PRESTIGE_8";
    private EngineSweetieRules() { }
    public static Map<String,Object> freezeSkill(Map<String,Object> original) {
        var copy=new LinkedHashMap<>(original);
        if(LEGACY.equals(s(copy,"effect_id"))) {
            copy.put("source_effect_id",s(copy,"effect_id"));copy.put("source_trigger_timing",s(copy,"trigger_timing"));
            copy.put("effect_id",EngineAdmission.SWEETIE_REROLL);copy.put("trigger_timing","BEFORE_FINAL_CONFIRMATION");
            copy.put("rules",Map.of("chainPerPersonalTurn",1,"freeRerolls",1,"paidRerolls",1,"paidSocialCost",1,"successRestriction",false,"timeoutSeconds",120));
        } else if(BOND.equals(s(copy,"effect_id"))) {
            copy.put("required_partners",List.of("APPLE_BLOOM","SCOOTALOO","SWEETIE_BELLE"));copy.put("reward_prestige",8);
            copy.put("runtime_enabled",false);copy.put("unavailable_reason","DEPENDENCY_NOT_ADMITTED");
        }
        return copy;
    }
}
