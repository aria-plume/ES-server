package com.ariaplume.es.game.engine.review.team;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.partner.PartnerActiveEffect;
import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;

// 主动框架先在同一事务抢占次数。选择结果绑定该行与持有实例，不另设一条生命周期。
public final class TeamDecisions {
    public static final String REWRITE="STARLIGHT_REWRITE_HISTORY_CHOOSE_BOND_TARGET";
    public static final String COPY="APPLE_BLOOM_COPY_PARTNER_ACTIVE_SKILL";
    public static final String MASTER="SUNSET_MASTER_SISTER_CHOICE";
    public static final String REFORM="BOND_STARLIGHT_TRIXIE_REFORM_GAIN_PRESTIGE_5";
    public static final String CMC="BOND_CMC_GAIN_PRESTIGE_8";
    public static final String LUNA="BOND_LUNA_CELESTIA_MATCH_HIGHEST_PRESTIGE";
    private static final String PREFIX="SKILL_ONCE:PARTNER_ACTIVE:";

    private TeamDecisions(){}

    public static void record(EngineStore store,PartnerActiveEffect.Context context,Map<String,Object> choice){
        var data=new LinkedHashMap<>(choice);
        data.put("playerPartnerId",context.instance());
        store.changed("UPDATE game_phase_execution SET result_json=? WHERE game_id=? AND player_id=? AND personal_turn_no=0 "
                +"AND phase='EVENT' AND effect_code=? AND status='DONE' AND result_json IS NULL",
                json(data),context.game(),context.player(),PREFIX+s(context.skill(),"effect_id"));
    }

    public static Map<String,Map<String,Object>> load(EngineStore store,long game,long player){
        var result=new LinkedHashMap<String,Map<String,Object>>();
        for(var row:store.rows("SELECT effect_code,result_json FROM game_phase_execution WHERE game_id=? AND player_id=? "
                +"AND personal_turn_no=0 AND phase='EVENT' AND status='DONE' AND effect_code IN (?,?,?)",
                game,player,PREFIX+REWRITE,PREFIX+COPY,PREFIX+MASTER)){
            if(row.get("result_json")!=null)result.put(s(row,"effect_code").substring(PREFIX.length()),Map.copyOf(object(row.get("result_json"))));
        }
        return Map.copyOf(result);
    }
}
