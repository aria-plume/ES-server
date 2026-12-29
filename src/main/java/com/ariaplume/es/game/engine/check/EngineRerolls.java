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
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.check.CoordinatedChecks coordinated;
    private boolean checkPhase(PendingGameCheck c,Map<String,Object> state){return "MIDDLE".equals(s(state,"phase")) || coordinated.allowsPhase(c,"START") && "START".equals(s(state,"phase"));}
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.skill.SkillDispatcher skills;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.theft.EngineTheft theft;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EnginePendingVersions versions;
    private final EngineStore store;private final EngineFacts facts;private final EngineCheckContext context;
    @org.springframework.beans.factory.annotation.Autowired private EngineServerDice serverDice;
    public EngineRerolls(EngineStore store,EngineFacts facts,EngineCheckContext context){this.store=store;this.facts=facts;this.context=context;}
    public PendingCheckVO view(PendingGameCheck c) {
        var vo=new PendingCheckVO(c);var clock=store.clock(c.getGameId(),c.getPlayerId());
        boolean thisTurn=Objects.equals(c.getPersonalTurnNo(),n(clock,"personal_turn_no"));
        var usage=com.ariaplume.es.game.engine.skill.SkillUsageService.reroll(store,c);
        Integer cost=skills.rerollCost(c);String reason=null;
        var state=store.state(c.getGameId());var session=store.one("SELECT * FROM game_session WHERE id=?",c.getGameId());
        String confirmReason=confirmationReason(c,state,session,clock);
        vo.setConfirmationCapability(confirmReason==null,confirmReason);
        if(EngineServerDice.enabled(c)){
            String drawReason=confirmReason!=null?confirmReason:EngineServerDice.current(c).isEmpty()?null:"ALREADY_GENERATED";
            vo.setDrawCapability(drawReason==null,drawReason,null);
        }
        if(com.ariaplume.es.game.engine.theft.EngineTheft.owns(c) && theft.controlReason(c,false)!=null)reason=theft.controlReason(c,false);
        else if(com.ariaplume.es.game.engine.theft.EngineTheft.owns(c) && n(state,"current_player_id")!=c.getPlayerId())reason="THEFT_DEFENDER_CANNOT_REROLL";
        else if(!EngineAdmission.activeDice(state))reason="BATCH_NOT_SUPPORTED";
        else if(!"WAITING_ROLL".equals(c.getStatus()))reason="CHECK_FINALIZED";
        else if(!"RUNNING".equals(s(session,"status")) || !checkPhase(c,state) || n(state,"current_player_id")!=c.getPlayerId() || !Objects.equals(c.getStateVersion(),n(session,"state_version")))reason="CONTEXT_CHANGED";
        else if(context.damage(c)!=null)reason="PREPARATION_DAMAGED";
        else if(!thisTurn)reason="PERSONAL_TURN_CHANGED";
        else if(c.getExpiresAt()==null || !c.getExpiresAt().isAfter(LocalDateTime.now()))reason="DEADLINE_EXPIRED";
        else reason=skills.rerollReason(c,usage,sweetieSkill(c)!=null);
        if(reason==null && EngineServerDice.enabled(c) && EngineServerDice.current(c).isEmpty())reason="AWAITING_SERVER_DRAW";
        if(confirmReason==null && EngineServerDice.enabled(c) && EngineServerDice.current(c).isEmpty())vo.setConfirmationCapability(false,"AWAITING_SERVER_DRAW");
        vo.setRerollCapability(reason==null,cost,reason,usage.chain());
        if(com.ariaplume.es.game.engine.theft.EngineTheft.owns(c)){
            String drawReason=!context.valid(c,n(session,"state_version"))?"CONTEXT_CHANGED":theft.controlReason(c,true);
            if(drawReason==null && !EngineServerDice.current(c).isEmpty())drawReason="ALREADY_GENERATED";
            vo.setDrawCapability(drawReason==null,drawReason,null);vo.setTheft(theft.view(theft.row(c)));
        }return vo;
    }
    private String confirmationReason(PendingGameCheck c,Map<String,Object> state,Map<String,Object> session,Map<String,Object> clock) {
        if(!"WAITING_ROLL".equals(c.getStatus()))return "CHECK_FINALIZED";
        if(context.damage(c)!=null)return "PREPARATION_DAMAGED";
        if(coordinated.owns(c))return context.valid(c,n(session,"state_version"))?null:"CONTEXT_CHANGED";
        if(com.ariaplume.es.game.engine.theft.EngineTheft.owns(c))return context.valid(c,n(session,"state_version"))?theft.controlReason(c,false):"CONTEXT_CHANGED";
        var player=store.player(c.getGameId(),c.getPlayerId());
        if(!"RUNNING".equals(s(session,"status")) || !"MIDDLE".equals(s(state,"phase")) || n(state,"current_player_id")!=c.getPlayerId()
                || !Objects.equals(c.getStateVersion(),n(session,"state_version")) || !Objects.equals(c.getTurnSeq(),n(session,"current_turn_seq"))
                || !Objects.equals(c.getQuestPointCellId(),n(player,"current_cell_id")) || !Objects.equals(c.getUserId(),n(player,"user_id")))return "CONTEXT_CHANGED";
        {
            if(!Objects.equals(c.getPersonalTurnNo(),n(clock,"personal_turn_no")))return "PERSONAL_TURN_CHANGED";
        }
        return null;
    }
    public record Authorization(int socialSpent,String effectId,String skillName) {}
    public Authorization authorize(PendingGameCheck c,long version,int round) {
        if(!"WAITING_ROLL".equals(c.getStatus()))throw new BusinessException("CANCELLED".equals(c.getStatus())?ErrorCode.CHECK_CANCELLED:ErrorCode.CHECK_ALREADY_COMPLETED);
        if(!Objects.equals(c.getStateVersion(),version))throw new BusinessException(ErrorCode.GAME_STATE_VERSION_EXPIRED);
        if(!Objects.equals(c.getAuthorizationRound(),round))throw new BusinessException(ErrorCode.CHECK_AUTHORIZATION_EXPIRED);
        if(!context.valid(c,n(store.one("SELECT state_version FROM game_session WHERE id=?",c.getGameId()),"state_version")))throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        var capability=view(c);
        if(!Boolean.TRUE.equals(capability.getCanReroll()))throw new BusinessException("SOCIAL_NOT_ENOUGH".equals(capability.getRerollUnavailableReason())?ErrorCode.RESOURCE_NOT_ENOUGH:"DEADLINE_EXPIRED".equals(capability.getRerollUnavailableReason())?ErrorCode.CHECK_DEADLINE_EXPIRED:ErrorCode.CHECK_REROLL_UNAVAILABLE,capability.getRerollUnavailableReason());
        int cost=capability.getNextRerollSocialCost();long game=c.getGameId(),player=c.getPlayerId();
        // 在授权事务内保留实际授予资格的本局技能副本，不在结算后反查队伍猜测来源。
        var skill=sweetieSkill(c);
        if(skill==null)throw new BusinessException(ErrorCode.CHECK_REROLL_UNAVAILABLE);
        String skillName=skillName(skill);
        versions.increment(game,c.getId());
        com.ariaplume.es.game.engine.skill.SkillUsageService.claimReroll(store,c,cost);
        facts.resource(game,player,"SOCIAL",-cost,"SWEETIE_REROLL",Map.of("checkId",c.getId(),"authorizationRound",round+1));
        var expiry=LocalDateTime.now().plusSeconds(120).withNano(0);
        store.changed("UPDATE pending_game_check SET authorization_round=?,free_reroll_used=1,paid_reroll_used=?,state_version=?,remaining_social=?,expires_at=?,updated_at=NOW() WHERE id=? AND game_id=? AND status='WAITING_ROLL' AND state_version=? AND authorization_round=?",round+1,cost==1?1:0,version+1,n(store.player(game,player),"current_social_points"),expiry,c.getId(),game,version,round);
        c.setAuthorizationRound(round+1);c.setFreeRerollUsed(true);c.setPaidRerollUsed(cost==1);c.setStateVersion(version+1);c.setExpiresAt(expiry);c.setRemainingSocial((int)n(store.player(game,player),"current_social_points"));
        serverDice.invalidate(c);
        facts.event(game,player,com.ariaplume.es.history.constant.GameEventTypes.CHECK_REROLL_AUTHORIZED,"PENDING_CHECK",c.getId(),"CHECK",c.getId(),"AUTHORIZED","AUTHORIZATION_ROUND",1,
                Map.of("authorizationRound",round+1,"socialCost",cost,"personalTurnNo",c.getPersonalTurnNo(),"expiresAt",expiry.toString(),"source",s(skill,"effect_id")));
        return new Authorization(cost,s(skill,"effect_id"),skillName);
    }
    private Map<String,Object> sweetieSkill(PendingGameCheck check) {
        long game=check.getGameId(),player=check.getPlayerId();
        var excluded=com.ariaplume.es.game.engine.theft.EngineTheft.owns(check) && Boolean.TRUE.equals(object(check.getPreparationJson()).get("defender"))?com.ariaplume.es.game.engine.theft.EngineTheftEquipment.excluded(object(check.getPreparationJson()),"PARTNER"):Set.<Long>of();
        var found=skills.dispatch(new com.ariaplume.es.game.engine.skill.SkillContext(game,player,com.ariaplume.es.game.engine.skill.SkillContext.Timing.REROLL,Map.of(),excluded));
        if(found.size()>1)throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"甜贝儿技能来源重复");return found.isEmpty()?null:found.get(0).values();
    }
    private String skillName(Map<String,Object> skill) {
        String name=s(skill,"skill_name");if(name!=null && !name.isBlank())return name;
        // 历史技能副本只有带标题的牌面文字；这里只提取展示名，不解析玩法规则。
        String text=s(skill,"skill_text");
        if(text!=null && text.startsWith("“")){
            int end=text.indexOf('”',1);if(end>1)return text.substring(1,end);
        }
        throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"甜贝儿重投技能副本缺少展示名称");
    }
}
