package com.ariaplume.es.game.engine.check;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineRerolls {
    private final EngineStore store;private final EngineFacts facts;private final EngineCheckContext context;
    public EngineRerolls(EngineStore store,EngineFacts facts,EngineCheckContext context){this.store=store;this.facts=facts;this.context=context;}
    public PendingCheckVO view(PendingGameCheck c) {
        var vo=new PendingCheckVO(c);var clock=store.clock(c.getGameId(),c.getPlayerId());
        boolean thisTurn=Objects.equals(c.getPersonalTurnNo(),n(clock,"personal_turn_no"));
        boolean claimed=clock.get("sweetie_chain_check_id")!=null && n(clock,"sweetie_chain_personal_turn")==n(clock,"personal_turn_no");
        var bound=claimed?store.optional("SELECT id,status,free_reroll_used,paid_reroll_used FROM pending_game_check WHERE game_id=? AND player_id=? AND id=?",c.getGameId(),c.getPlayerId(),n(clock,"sweetie_chain_check_id")):null;
        Integer cost=Boolean.TRUE.equals(c.getFreeRerollUsed())?1:0;String reason=null;
        var state=store.state(c.getGameId());var session=store.one("SELECT * FROM game_session WHERE id=?",c.getGameId());
        String confirmReason=confirmationReason(c,state,session,clock);
        vo.setConfirmationCapability(confirmReason==null,confirmReason);
        if(!EngineAdmission.activeDice(state))reason="BATCH_NOT_SUPPORTED";
        else if(!"WAITING_ROLL".equals(c.getStatus()))reason="CHECK_FINALIZED";
        else if(!"RUNNING".equals(s(session,"status")) || !"MIDDLE".equals(s(state,"phase")) || n(state,"current_player_id")!=c.getPlayerId() || !Objects.equals(c.getStateVersion(),n(session,"state_version")))reason="CONTEXT_CHANGED";
        else if(context.damage(c)!=null)reason="PREPARATION_DAMAGED";
        else if(!thisTurn)reason="PERSONAL_TURN_CHANGED";
        else if(c.getExpiresAt()==null || !c.getExpiresAt().isAfter(LocalDateTime.now()))reason="DEADLINE_EXPIRED";
        else if(!hasSweetie(c.getGameId(),c.getPlayerId()))reason="NO_ACTIVE_SWEETIE_BELLE";
        else if(claimed && n(clock,"sweetie_chain_check_id")!=c.getId())reason="CHAIN_OWNED_BY_OTHER_CHECK";
        else if(claimed && (!Boolean.TRUE.equals(c.getFreeRerollUsed()) || bound==null))reason="CHAIN_STATE_INVALID";
        else if(Boolean.TRUE.equals(c.getPaidRerollUsed()))reason="CHAIN_EXHAUSTED";
        else if(Boolean.TRUE.equals(c.getFreeRerollUsed()) && (!claimed || n(clock,"sweetie_chain_check_id")!=c.getId()))reason="CHAIN_STATE_INVALID";
        else if(cost>n(store.player(c.getGameId(),c.getPlayerId()),"current_social_points"))reason="SOCIAL_NOT_ENOUGH";
        var chain=new LinkedHashMap<String,Object>();chain.put("personalTurnNo",n(clock,"personal_turn_no"));chain.put("claimed",claimed);
        chain.put("checkId",claimed?n(clock,"sweetie_chain_check_id"):null);chain.put("status",!claimed?"UNCLAIMED":bound==null?"INVALID":"WAITING_ROLL".equals(s(bound,"status"))?"OPEN":"CLOSED");
        chain.put("freeUsed",bound!=null && n(bound,"free_reroll_used")==1);chain.put("paidUsed",bound!=null && n(bound,"paid_reroll_used")==1);
        vo.setRerollCapability(reason==null,cost,reason,chain);return vo;
    }
    private String confirmationReason(PendingGameCheck c,Map<String,Object> state,Map<String,Object> session,Map<String,Object> clock) {
        if(!"WAITING_ROLL".equals(c.getStatus()))return "CHECK_FINALIZED";
        if(context.damage(c)!=null)return "PREPARATION_DAMAGED";
        var player=store.player(c.getGameId(),c.getPlayerId());
        if(!"RUNNING".equals(s(session,"status")) || !"MIDDLE".equals(s(state,"phase")) || n(state,"current_player_id")!=c.getPlayerId()
                || !Objects.equals(c.getStateVersion(),n(session,"state_version")) || !Objects.equals(c.getTurnSeq(),n(session,"current_turn_seq"))
                || !Objects.equals(c.getQuestPointCellId(),n(player,"current_cell_id")) || !Objects.equals(c.getUserId(),n(player,"user_id")))return "CONTEXT_CHANGED";
        if(EngineAdmission.activeDice(state)) {
            if(!Objects.equals(c.getPersonalTurnNo(),n(clock,"personal_turn_no")))return "PERSONAL_TURN_CHANGED";
        }
        return null;
    }
    public void authorize(PendingGameCheck c,long version,int round) {
        if(!"WAITING_ROLL".equals(c.getStatus()))throw new BusinessException("CANCELLED".equals(c.getStatus())?ErrorCode.CHECK_CANCELLED:ErrorCode.CHECK_ALREADY_COMPLETED);
        if(!Objects.equals(c.getStateVersion(),version))throw new BusinessException(ErrorCode.GAME_STATE_VERSION_EXPIRED);
        if(!Objects.equals(c.getAuthorizationRound(),round))throw new BusinessException(ErrorCode.CHECK_AUTHORIZATION_EXPIRED);
        if(!context.valid(c,n(store.one("SELECT state_version FROM game_session WHERE id=?",c.getGameId()),"state_version")))throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        var capability=view(c);
        if(!Boolean.TRUE.equals(capability.getCanReroll()))throw new BusinessException("SOCIAL_NOT_ENOUGH".equals(capability.getRerollUnavailableReason())?ErrorCode.RESOURCE_NOT_ENOUGH:"DEADLINE_EXPIRED".equals(capability.getRerollUnavailableReason())?ErrorCode.CHECK_DEADLINE_EXPIRED:ErrorCode.CHECK_REROLL_UNAVAILABLE,capability.getRerollUnavailableReason());
        int cost=capability.getNextRerollSocialCost();long game=c.getGameId(),player=c.getPlayerId();
        store.changed("UPDATE game_session SET state_version=state_version+1 WHERE id=? AND state_version=?",game,version);
        if(cost==0)store.changed("UPDATE game_player_runtime SET sweetie_chain_check_id=?,sweetie_chain_personal_turn=? WHERE game_id=? AND player_id=? AND (sweetie_chain_personal_turn IS NULL OR sweetie_chain_personal_turn<>?)",c.getId(),c.getPersonalTurnNo(),game,player,c.getPersonalTurnNo());
        facts.resource(game,player,"SOCIAL",-cost,"SWEETIE_REROLL",Map.of("checkId",c.getId(),"authorizationRound",round+1));
        var expiry=LocalDateTime.now().plusSeconds(120).withNano(0);
        store.changed("UPDATE pending_game_check SET authorization_round=?,free_reroll_used=1,paid_reroll_used=?,state_version=?,remaining_social=?,expires_at=?,updated_at=NOW() WHERE id=? AND game_id=? AND status='WAITING_ROLL' AND state_version=? AND authorization_round=?",round+1,cost==1?1:0,version+1,n(store.player(game,player),"current_social_points"),expiry,c.getId(),game,version,round);
        c.setAuthorizationRound(round+1);c.setFreeRerollUsed(true);c.setPaidRerollUsed(cost==1);c.setStateVersion(version+1);c.setExpiresAt(expiry);c.setRemainingSocial((int)n(store.player(game,player),"current_social_points"));
        facts.event(game,player,com.ariaplume.es.history.constant.GameEventTypes.CHECK_REROLL_AUTHORIZED,"PENDING_CHECK",c.getId(),"CHECK",c.getId(),"AUTHORIZED","AUTHORIZATION_ROUND",1,
                Map.of("authorizationRound",round+1,"socialCost",cost,"personalTurnNo",c.getPersonalTurnNo(),"expiresAt",expiry.toString(),"source",EngineAdmission.SWEETIE_REROLL));
    }
    private boolean hasSweetie(long game,long player) {
        for(var p:store.rows("SELECT p.partner_id,p.id FROM player_partner p JOIN game_partner_activation a ON a.player_partner_id=p.id AND a.game_id=p.game_id WHERE p.game_id=? AND p.player_id=? AND p.status='ACTIVE' AND a.effective_personal_turn<=?",game,player,n(store.clock(game,player),"personal_turn_no"))) {
            var config=store.admitted(game,ResourceKind.PARTNER,n(p,"partner_id"));
            if(!"SWEETIE_BELLE".equals(s(config,"partner_code")))continue;
            var skills=store.configs(game,ResourceKind.PARTNER_SKILL,true).stream().filter(s->n(s,"partner_id")==n(p,"partner_id") && EngineAdmission.SWEETIE_REROLL.equals(s(s,"effect_id"))).toList();
            if(skills.size()!=1 || !Objects.equals(object(skills.get(0).get("rules")),Map.of("chainPerPersonalTurn",1,"freeRerolls",1,"paidRerolls",1,"paidSocialCost",1,"successRestriction",false,"timeoutSeconds",120)))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"甜贝儿重投规则副本缺失或损坏");
            return true;
        }
        return false;
    }
}
