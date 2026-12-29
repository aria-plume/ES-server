package com.ariaplume.es.game.engine.turn;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.pending.PendingService;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.quest.event.QuestRewardItemEventService;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EnginePhases {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.relics.RelicEffects relics;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.boss.BossReviewService bossOwnership;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.ReviewRuntime review;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.skill.BondLifecycleService bonds;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.resource.EngineEquipmentChanges equipmentChanges;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.skill.PartnerPresentations partnerPresentations;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.pending.PendingEffects pendingEffects;

    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.skill.SkillDispatcher skills;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.EngineApplePie applePie;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.reward.EngineItemChoices itemChoices;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.skill.SkillDispatcher characters;
    private static final String PARTNER_ACTIVATION="PARTNER_ACTIVATION";
    private final EngineStore store;private final EngineFacts facts;private final EngineAttributes attributes;
    private final EngineQuests quests;private final PendingService rewards;private final EngineSettlement settlement;
    private final QuestRewardItemEventService events;private final GamePlayerMapper players;
    public EnginePhases(EngineStore store,EngineFacts facts,EngineAttributes attributes,EngineQuests quests,PendingService rewards,
                        EngineSettlement settlement,QuestRewardItemEventService events,GamePlayerMapper players){
        this.store=store;this.facts=facts;this.attributes=attributes;this.quests=quests;this.rewards=rewards;this.settlement=settlement;this.events=events;this.players=players;
    }
    public void begin(long gameId,long playerId,boolean extra,Long resume) {
        beginState(gameId,playerId,extra,resume);
        resume(gameId);
    }
    private void beginState(long gameId,long playerId,boolean extra,Long resume) {
        store.changed("UPDATE game_player_runtime SET personal_turn_no=personal_turn_no+1 WHERE game_id=? AND player_id=?",gameId,playerId);
        store.changed("UPDATE game_engine_state SET phase='BEFORE_START',phase_cursor=0,current_player_id=?,is_extra=?,resume_player_id=?,paused_reason=NULL WHERE game_id=?",playerId,extra?1:0,resume,gameId);
        if(EngineAdmission.completeStay(store.state(gameId)))facts.turnBoundary(gameId,playerId,"TURN_ENTERED","BEFORE_START","TURN_ENTRY");
    }
    public void end(long gameId) {
        store.changed("UPDATE game_engine_state SET phase='END',phase_cursor=0 WHERE game_id=? AND phase='MIDDLE'",gameId);
        resume(gameId);
    }
    public void resume(long gameId) {
        for(int bounded=0;bounded<100;bounded++) {
            events.flush(GameOperationEventScope.current());
            if(running(gameId))bossOwnership.settleOwnership(gameId);
            if(review.waitingCheck(gameId))return;
            if(running(gameId))itemChoices.readyStorybooks(gameId);
            if(running(gameId))rewards.refresh(gameId);
            if(!running(gameId) || rewards.head(gameId)!=null)return;
            var state=store.state(gameId);long playerId=n(state,"current_player_id");String phase=s(state,"phase");int cursor=(int)n(state,"phase_cursor");
            if(s(state,"paused_reason")!=null)return;
            if(phase.equals("MIDDLE"))return;
            if(phase.equals("BEFORE_START")) {
                if(!effects(gameId,playerId,phase,null))return;
                phase(gameId,"START",0);continue;
            }
            if(phase.equals("START")) {
                switch(cursor) {
                    case 0 -> once(gameId,playerId,"START","RESOURCE_REFRESH",-1000000,()->refresh(gameId,playerId));
                    case 1 -> once(gameId,playerId,"START","SKIP_DECISION",-900000,()->skipDecision(gameId,playerId));
                    case 2 -> {once(gameId,playerId,"START","CHARACTER_START_CHOICE",-800000,()->characters.startChoice(gameId,playerId));if(rewards.head(gameId)!=null)return;review.start(gameId,playerId);if(!running(gameId) || review.waitingCheck(gameId) || rewards.head(gameId)!=null)return;once(gameId,playerId,"START","PARTNER_BOND_LIFECYCLE",-700000,()->bonds.start(gameId,playerId));if(rewards.head(gameId)!=null)return;if(!effects(gameId,playerId,phase,"PARTNER"))return;}
                    case 3 -> {once(gameId,playerId,"START","QUEST_TIMER",0,()->quests.onPersonalTurnStart(gameId,playerId));if(!effects(gameId,playerId,phase,"QUEST"))return;}
                    case 4 -> {once(gameId,playerId,"START","ITEM_START_CHOICES",0,()->itemChoices.turnStart(gameId,playerId));if(rewards.head(gameId)!=null)return;if(!effects(gameId,playerId,phase,"ITEM"))return;}
                    case 5 -> {once(gameId,playerId,"START","RELIC_BADGE",0,()->relics.offerBadge(gameId,playerId));if(rewards.head(gameId)!=null)return;if(!effects(gameId,playerId,phase,"OPTIONAL"))return;}
                    case 6 -> once(gameId,playerId,"START","OPENING_SKILL",1000000,()->characters.opening(gameId,playerId));
                    default -> {phase(gameId,"MIDDLE",0);if(skipMarked(gameId,playerId))phase(gameId,"END",0);continue;}
                }
                if(!"START".equals(s(store.state(gameId),"phase")))continue;
                store.changed("UPDATE game_engine_state SET phase_cursor=phase_cursor+1 WHERE game_id=? AND phase='START' AND phase_cursor=?",gameId,cursor);
                continue;
            }
            if(phase.equals("END")) {
                boolean completeStay=EngineAdmission.completeStay(state);
                if(completeStay && cursor==3) {
                    facts.turnBoundary(gameId,playerId,"TURN_COMPLETED","END","TURN_COMPLETION");
                    store.changed("UPDATE game_engine_state SET phase_cursor=4 WHERE game_id=? AND phase='END' AND phase_cursor=3",gameId);continue;
                }
                switch(completeStay && cursor>3?cursor-1:cursor) {
                    case 0 -> {review.end(gameId,playerId);if(!running(gameId) || review.waitingCheck(gameId) || rewards.head(gameId)!=null)return;if(!effects(gameId,playerId,phase,null))return;}
                    case 1 -> once(gameId,playerId,"END","END_FACT",0,()->facts.event(gameId,playerId,"TURN_ENDED","PLAYER",playerId,"TURN",null,"SUCCESS",null,null,Map.of()));
                    case 2 -> once(gameId,playerId,"END","DURATION_EXPIRY",1000,()->{expire(gameId,playerId);characters.ensureOrganization(gameId,playerId);});
                    case 3 -> {
                        if(settlement.scanAtEnd(gameId)){
                            // 排名和结束事实先落定；获胜也收尾，但不再交接。
                            events.flush(GameOperationEventScope.current());
                            finishPartnerActivation(gameId,playerId);
                            return;
                        }
                    }
                    default -> {
                        // 沿用旧交接游标（含全员离线暂停），收尾记录负责跨重启去重。
                        finishPartnerActivation(gameId,playerId);
                        if(rewards.head(gameId)!=null)return;
                        handoff(gameId,playerId);continue;
                    }
                }
                store.changed("UPDATE game_engine_state SET phase_cursor=phase_cursor+1 WHERE game_id=? AND phase='END' AND phase_cursor=?",gameId,cursor);
                continue;
            }
            throw new IllegalStateException("未知持久化回合阶段："+phase);
        }
        // 有界批次提交游标，后台从持久化位置继续，避免连续跳回合导致递归或长事务。
    }
    private void refresh(long gameId,long playerId) {
        var calculation=attributes.detail(gameId,playerId,Set.of(),Set.of());var values=calculation.attributes().highest();var p=store.player(gameId,playerId);
        facts.resource(gameId,playerId,"SPEED",Math.max(0,values.get("speed"))-(int)n(p,"current_speed_points"),"TURN_REFRESH",Map.of());
        facts.resource(gameId,playerId,"SOCIAL",Math.max(0,values.get("social"))-(int)n(p,"current_social_points"),"TURN_REFRESH",Map.of());
        long speed=Math.max(0,n(store.player(gameId,playerId),"current_speed_points")-n(p,"current_speed_points")),social=Math.max(0,n(store.player(gameId,playerId),"current_social_points")-n(p,"current_social_points"));
        for(var result:calculation.teamEffects())if("PARTNER".equals(result.sourceType())){long actualSpeed=Math.min(speed,Math.max(0,n(result.values(),"speed"))),actualSocial=Math.min(social,Math.max(0,n(result.values(),"social")));if(actualSpeed>0 || actualSocial>0)partnerPresentations.effect(gameId,playerId,result.sourceId(),result.effectId(),Map.of("speedGranted",actualSpeed,"socialGranted",actualSocial,"personalTurnNo",n(store.clock(gameId,playerId),"personal_turn_no")));speed-=actualSpeed;social-=actualSocial;}
    }
    private void expire(long gameId,long playerId) {
        for(var effect:store.rows("SELECT * FROM game_runtime_effect WHERE game_id=? AND player_id=? AND status='ACTIVE' AND expires_personal_turn<=? ORDER BY priority,id",gameId,playerId,n(store.clock(gameId,playerId),"personal_turn_no"))) {
            store.changed("UPDATE game_runtime_effect SET status='EXPIRED' WHERE id=? AND game_id=? AND status='ACTIVE'",n(effect,"id"),gameId);
            var expiry=new LinkedHashMap<String,Object>();expiry.put("sourceCode",s(effect,"source_code"));expiry.put("sourceKey",s(effect,"source_key"));
            expiry.put("startsPersonalTurn",n(effect,"starts_personal_turn"));expiry.put("expiresPersonalTurn",n(effect,"expires_personal_turn"));
            var payload=object(effect.get("payload_json"));if(payload.get("source")!=null)expiry.put("itemSource",payload.get("source"));
            facts.event(gameId,playerId,"EFFECT_EXPIRED","EFFECT",n(effect,"id"),"EFFECT",n(effect,"id"),"SUCCESS","EFFECT_STATUS",null,expiry);
            if("BRIAN_ATTRIBUTE".equals(s(effect,"source_code")))publicOperations.character(gameId,playerId,"END_ATTRIBUTE_RECLAIMED",Map.of("attributeType",s(payload,"attributeType"),"amount",-n(payload,"amount")));
        }
    }
    private void skipDecision(long gameId,long playerId) {
        var clock=store.clock(gameId,playerId);boolean pie=applePie.consumeSkip(gameId,playerId);if(n(clock,"skip_turns")<=0 && !pie)return;
        if(n(clock,"skip_turns")>0)store.changed("UPDATE game_player_runtime SET skip_turns=skip_turns-1 WHERE player_id=? AND skip_turns>0",playerId);
        long turn=n(clock,"personal_turn_no");
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,expires_personal_turn,status) VALUES(?,?,'SKIP_CURRENT',?,'MIDDLE',0,'{}',?,?,'ACTIVE')",gameId,playerId,"SKIP:"+turn,turn,turn);
    }
    public void skipCurrent(long gameId,long playerId) {
        if(n(store.state(gameId),"current_player_id")!=playerId)throw new IllegalStateException("跳过当前回合目标错误");
        phase(gameId,"END",0);resume(gameId);
    }
    private boolean skipMarked(long gameId,long playerId){return !store.rows("SELECT id FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code='SKIP_CURRENT' AND status='ACTIVE' AND starts_personal_turn=?",gameId,playerId,n(store.clock(gameId,playerId),"personal_turn_no")).isEmpty();}
    private void finishPartnerActivation(long gameId,long playerId) {
        onceWithResult(gameId,playerId,"END",PARTNER_ACTIVATION,0,()->activatePartners(gameId,playerId));
        events.flush(GameOperationEventScope.current());
    }
    private Map<String,Object> activatePartners(long gameId,long playerId) {
        var before=equipmentChanges.snapshot(gameId,playerId);
        long turn=n(store.clock(gameId,playerId),"personal_turn_no");
        var activated=new ArrayList<Long>();
        for(var p:store.rows("SELECT p.id,p.partner_id FROM player_partner p JOIN game_partner_activation a ON a.player_partner_id=p.id AND a.game_id=p.game_id AND a.player_id=p.player_id WHERE p.game_id=? AND p.player_id=? AND p.status='PENDING_ACTIVE' AND a.effective_personal_turn<=? ORDER BY p.id",gameId,playerId,turn+1)) {
            long id=n(p,"id"),partner=n(p,"partner_id");
            store.admitted(gameId,ResourceKind.PARTNER,partner);
            store.changed("UPDATE player_partner SET status='ACTIVE' WHERE id=? AND game_id=? AND player_id=? AND status='PENDING_ACTIVE'",id,gameId,playerId);
            facts.event(gameId,playerId,"PARTNER_ACTIVATED","PLAYER_PARTNER",id,"PARTNER",partner,"SUCCESS","PARTNER_STATUS",null,
                    Map.of("fromStatus","PENDING_ACTIVE","toStatus","ACTIVE","source","END_PARTNER_ACTIVATION"));
            activated.add(id);
        }
        // 已结束局只清理失效装备状态，不再创建无法操作的局内整理队首。
        if(running(gameId))equipmentChanges.reconcile(gameId,playerId,before,true,"PARTNER_CAPACITY_LOSS");
        else equipmentChanges.cleanup(gameId,playerId,before);
        return Map.of("activatedPlayerPartnerIds",activated);
    }

    private boolean effects(long gameId,long playerId,String phase,String category) {
        long turn=n(store.clock(gameId,playerId),"personal_turn_no");
        for(var effect:store.rows("SELECT * FROM game_runtime_effect WHERE game_id=? AND player_id=? AND phase=? AND status='ACTIVE' AND starts_personal_turn<=? AND (expires_personal_turn IS NULL OR expires_personal_turn>=?) ORDER BY priority,id",gameId,playerId,phase,turn,turn)) {
            var payload=object(effect.get("payload_json"));if(category!=null && !category.equals(payload.get("category")))continue;
            once(gameId,playerId,phase,"EFFECT:"+n(effect,"id"),(int)n(effect,"priority"),()->applyEffect(gameId,playerId,effect,payload));
            events.flush(GameOperationEventScope.current());if(!running(gameId) || rewards.head(gameId)!=null)return false;
        }
        return true;
    }
    private void applyEffect(long gameId,long playerId,Map<String,Object> effect,Map<String,Object> payload) {
        if(Boolean.TRUE.equals(payload.get("ordinaryOnly")) && n(store.state(gameId),"is_extra")==1)return;
        if(payload.get("requiredTag")!=null && !tag(store.config(gameId,ResourceKind.CELL,n(store.player(gameId,playerId),"current_cell_id")),s(payload,"requiredTag")))return;
        if(payload.get("frozenQuestReward")!=null){quests.settleFrozen(gameId,playerId,object(payload.get("frozenQuestReward")));return;}
        if("OPTIONAL".equals(s(payload,"category"))) {
            rewards.enqueue(gameId,playerId,"OPTIONAL",s(effect,"source_code"),n(effect,"id"),List.of(Map.of("cardId",n(effect,"id"),"effectPayload",payload)));return;
        }
        if("FORCED_TARGET".equals(s(payload,"category"))) {
            var candidates=store.rows("SELECT id FROM game_player WHERE game_id=? ORDER BY turn_order,id",gameId).stream().map(p->Map.<String,Object>of("cardId",n(p,"id"),"targetPlayerId",n(p,"id"),"effectPayload",payload)).toList();
            if(candidates.isEmpty())facts.event(gameId,playerId,"EFFECT_SKIPPED","EFFECT",n(effect,"id"),"EFFECT",n(effect,"id"),"NO_LEGAL_TARGET",null,null,Map.of());
            else rewards.enqueue(gameId,playerId,"FORCED_TARGET",s(effect,"source_code"),n(effect,"id"),candidates);
            return;
        }
        pendingEffects.applyPayload(gameId,playerId,payload,s(effect,"source_code"),n(effect,"id"));
    }
    private void once(long gameId,long playerId,String phase,String code,int priority,Runnable action) {
        onceWithResult(gameId,playerId,phase,code,priority,()->{action.run();return Map.of();});
    }
    private void onceWithResult(long gameId,long playerId,String phase,String code,int priority,java.util.function.Supplier<Map<String,Object>> action) {
        long turn=n(store.clock(gameId,playerId),"personal_turn_no");
        var done=store.optional("SELECT id,status FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=? AND phase=? AND effect_code=?",gameId,playerId,turn,phase,code);
        if(done!=null){if(!"DONE".equals(s(done,"status")))throw new IllegalStateException("阶段记录未完成");return;}
        var result=action.get();
        store.insert("INSERT INTO game_phase_execution(game_id,player_id,personal_turn_no,phase,effect_code,priority,status,result_json) VALUES(?,?,?,?,?,?,'DONE',?)",gameId,playerId,turn,phase,code,priority,json(result));
    }
    private void handoff(long gameId,long currentPlayerId) {
        var all=store.rows("SELECT * FROM game_player WHERE game_id=? ORDER BY turn_order,id",gameId);
        if(all.stream().noneMatch(p->n(p,"is_connected")==1)) {
            store.changed("UPDATE game_engine_state SET paused_reason='ALL_OFFLINE',phase_cursor=? WHERE game_id=?",EngineAdmission.completeStay(store.state(gameId))?5:4,gameId);return;
        }
        var state=store.state(gameId);
        var extra=store.optional("SELECT * FROM game_extra_turn_qualification WHERE game_id=? AND player_id=? AND status='QUEUED' ORDER BY priority,id LIMIT 1",gameId,currentPlayerId);
        var current=store.player(gameId,currentPlayerId);Map<String,Object> next=null;
        for(var p:all)if(n(p,"turn_order")>n(current,"turn_order")){next=p;break;}
        if(next==null)next=all.get(0);
        if(extra!=null) {
            store.changed("UPDATE game_extra_turn_qualification SET status='CONSUMED' WHERE id=? AND status='QUEUED'",n(extra,"id"));
            long resume=state.get("resume_player_id")==null?n(next,"id"):n(state,"resume_player_id");
            store.changed("UPDATE game_session SET current_turn_seq=current_turn_seq+1 WHERE id=?",gameId);
            beginState(gameId,currentPlayerId,true,resume);return;
        }
        if(state.get("resume_player_id")!=null)next=store.player(gameId,n(state,"resume_player_id"));
        int addRound=n(next,"turn_order")<=n(current,"turn_order")?1:0;
        store.changed("UPDATE game_session SET current_turn_seq=current_turn_seq+1,current_turn_user_id=?,current_round=current_round+? WHERE id=?",n(next,"user_id"),addRound,gameId);
        beginState(gameId,n(next,"id"),false,null);
    }
    private void phase(long gameId,String phase,int cursor){store.changed("UPDATE game_engine_state SET phase=?,phase_cursor=? WHERE game_id=?",phase,cursor,gameId);}
    private boolean running(long gameId){return "RUNNING".equals(s(store.one("SELECT status FROM game_session WHERE id=?",gameId),"status"));}
}
