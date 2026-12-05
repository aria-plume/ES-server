package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.game.engine.EngineAdmission;
import com.ariaplume.es.game.engine.EngineStore;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

public final class EnginePartnerPassives {
    public static final Map<String,String> EFFECTS=Map.of("LYRA","LYRA_PARTNER_OFFER_CARD_PLUS_1",
            "CHEESE_SANDWICH","CHEESE_RECRUIT_PRESTIGE_COST_MINUS_1","SCOOTALOO","SCOOTALOO_UNUSED_RESOURCE_NEXT_TURN_BONUS");

    private EnginePartnerPassives() {}

    public static boolean active(EngineStore store,long game,long player,String code) {
        if(!EngineAdmission.partnerRecruitment(store.state(game)))return false;
        return store.rows("""
                SELECT skill.config_json FROM player_partner p
                JOIN game_copy_partner c ON c.game_id=p.game_id AND c.source_id=p.partner_id AND c.admitted=1
                JOIN game_copy_partner_skill skill ON skill.game_id=c.game_id AND skill.parent_copy_id=c.id AND skill.admitted=1
                WHERE p.game_id=? AND p.player_id=? AND p.status='ACTIVE' AND c.logical_code=?
                """,game,player,code).stream().map(r->object(r.get("config_json")))
                .anyMatch(r->Objects.equals(EFFECTS.get(code),s(r,"effect_id")));
    }

    public static Map<String,Object> scootaloo(EngineStore store,long game,long player,long turn) {
        if(turn<=1 || !active(store,game,player,"SCOOTALOO"))return Map.of();
        if(store.optional("""
                SELECT p.id FROM player_partner p JOIN game_copy_partner c ON c.game_id=p.game_id AND c.source_id=p.partner_id
                JOIN game_partner_activation a ON a.game_id=p.game_id AND a.player_partner_id=p.id AND a.player_id=p.player_id
                WHERE p.game_id=? AND p.player_id=? AND p.status='ACTIVE' AND c.logical_code='SCOOTALOO'
                  AND a.effective_personal_turn<=?
                """,game,player,turn)==null)return Map.of();
        // 只取已完成的上一个人回合，不将其他玩家回合或本轮刷新当成支出。
        if(store.optional("SELECT id FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=? AND phase='END' AND effect_code='TURN_COMPLETION' AND status='DONE'",game,player,turn)!=null)
            return Map.of();
        var previous=store.optional("SELECT result_json FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=? AND phase='END' AND effect_code='TURN_COMPLETION' AND status='DONE'",game,player,turn-1);
        if(previous==null)return Map.of();
        long seq=n(object(previous.get("result_json")),"turnSeq");
        var bonus=new LinkedHashMap<String,Object>(Map.of("speed",3,"social",3));
        for(var event:store.rows("SELECT event_type,metadata FROM game_event_log WHERE game_id=? AND player_id=? AND turn_seq=? AND event_type IN('SPEED_SPENT','SOCIAL_SPENT') AND change_amount<0",game,player,seq)) {
            if(!"TURN_REFRESH".equals(s(object(event.get("metadata")),"source")))
                bonus.remove("SPEED_SPENT".equals(s(event,"event_type"))?"speed":"social");
        }
        return bonus;
    }
}
