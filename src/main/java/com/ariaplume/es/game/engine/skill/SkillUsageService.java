package com.ariaplume.es.game.engine.skill;
import com.ariaplume.es.game.engine.EngineStore;
import static com.ariaplume.es.game.engine.EngineStore.*;
import java.util.*;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
// 既有次数仍在原事务和对局锁内做条件写入。
public final class SkillUsageService {
    private SkillUsageService(){}
    public static int used(EngineStore store,long game,long player){return (int)n(store.clock(game,player),"skill_used");}
    public static void consume(EngineStore store,long game,long player,int before){store.changed("UPDATE game_player_runtime SET skill_used=skill_used+1 WHERE game_id=? AND player_id=? AND skill_used=?",game,player,before);}
    public record RerollUsage(long turn,boolean claimed,Map<String,Object> bound,Map<String,Object> chain,Map<String,Object> clock){}
    public static RerollUsage reroll(EngineStore store,PendingGameCheck c){
        var clock=store.clock(c.getGameId(),c.getPlayerId());long turn=n(clock,"personal_turn_no");boolean claimed=clock.get("sweetie_chain_check_id")!=null && n(clock,"sweetie_chain_personal_turn")==turn;
        var bound=claimed?store.optional("SELECT id,status,free_reroll_used,paid_reroll_used FROM pending_game_check WHERE game_id=? AND player_id=? AND id=?",c.getGameId(),c.getPlayerId(),n(clock,"sweetie_chain_check_id")):null;
        var chain=new LinkedHashMap<String,Object>();chain.put("personalTurnNo",turn);chain.put("claimed",claimed);chain.put("checkId",claimed?n(clock,"sweetie_chain_check_id"):null);chain.put("status",!claimed?"UNCLAIMED":bound==null?"INVALID":"WAITING_ROLL".equals(s(bound,"status"))?"OPEN":"CLOSED");chain.put("freeUsed",bound!=null && n(bound,"free_reroll_used")==1);chain.put("paidUsed",bound!=null && n(bound,"paid_reroll_used")==1);
        return new RerollUsage(turn,claimed,bound,chain,clock);
    }
    public static void claimReroll(EngineStore store,PendingGameCheck c,int cost){if(cost==0)store.changed("UPDATE game_player_runtime SET sweetie_chain_check_id=?,sweetie_chain_personal_turn=? WHERE game_id=? AND player_id=? AND (sweetie_chain_personal_turn IS NULL OR sweetie_chain_personal_turn<>?)",c.getId(),c.getPersonalTurnNo(),c.getGameId(),c.getPlayerId(),c.getPersonalTurnNo());}
    public static boolean triggered(EngineStore store,long game,long player,String key){return store.optional("SELECT id FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=0 AND phase='EVENT' AND effect_code=? AND status='DONE'",game,player,"SKILL_ONCE:"+key)!=null;}
    public static void claimOnce(EngineStore store,long game,long player,String key){store.insert("INSERT INTO game_phase_execution(game_id,player_id,personal_turn_no,phase,effect_code,priority,status) VALUES(?,?,0,'EVENT',?,0,'DONE')",game,player,"SKILL_ONCE:"+key);}
}
