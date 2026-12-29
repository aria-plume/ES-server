package com.ariaplume.es.game.publicoperation;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.check.EngineCheckFacade;
import com.ariaplume.es.history.service.GameOperationEventScope;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.publicoperation.PublicOperationDTO.*;

@Service
public class GamePublicOperations {
    private static final Set<String> CHECK_ACTIONS=Set.of("WORK","DRAW_PARTNER_OFFER","MOVE_ONE_STEP","QUEST_SOCIAL_CHECK","QUEST_FULL_SOCIAL_CHECK");
    private final EngineStore store;private final PublicOperationProjector projector;private final CurrentUserProvider users;private final ObjectProvider<EngineCheckFacade> checks;
    public GamePublicOperations(EngineStore store,PublicOperationProjector projector,CurrentUserProvider users,ObjectProvider<EngineCheckFacade> checks){this.store=store;this.projector=projector;this.users=users;this.checks=checks;}
    private String cursor(long game,long seq){return game+":"+seq;}
    private boolean writing(){return TransactionSynchronizationManager.isActualTransactionActive() && !TransactionSynchronizationManager.isCurrentTransactionReadOnly();}
    private void lock(long game){if(store.optional("SELECT id FROM game_session WHERE id=? FOR UPDATE",game)==null)throw new BusinessException(ErrorCode.GAME_NOT_FOUND);}
    private long top(long game){
        try{
            long seq=n(store.one("SELECT public_operation_seq FROM game_session WHERE id=?"+(writing()?" FOR UPDATE":""),game),"public_operation_seq");
            if(seq>0 && store.optional("SELECT operation_seq FROM game_public_operation WHERE game_id=? AND operation_seq=?"+(writing()?" FOR UPDATE":""),game,seq)==null)throw schema("公共序号的末尾事件缺失");
            return seq;
        }catch(org.springframework.jdbc.BadSqlGrammarException missing){throw schema("公共轮询结构未安装");}
    }
    private BusinessException schema(String reason){return new BusinessException(ErrorCode.GAME_ENGINE_SCHEMA_REQUIRED,reason);}
    private long authorize(long game,String auth){long user=users.getCurrentUserId(auth);var p=store.optional("SELECT id FROM game_player WHERE game_id=? AND user_id=?",game,user);if(p==null)throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED);authorizePlayer(game,n(p,"id"));return n(p,"id");}
    public void authorizePlayer(long game,long player){
        if(store.optional("SELECT p.id FROM game_player p JOIN app_user u ON u.id=p.user_id WHERE p.game_id=? AND p.id=?",game,player)==null)throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED);
        var room=store.optional("SELECT id FROM room WHERE current_game_id=?",game);
        if(room!=null && store.optional("SELECT m.id FROM room_member m JOIN game_player p ON p.user_id=m.user_id WHERE m.room_id=? AND p.game_id=? AND p.id=? AND m.left_at IS NULL",n(room,"id"),game,player)==null)throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED,"公共同步身份已撤销");
    }
    // 只保存流程，不保存玩家列表、背包、货架或整局快照。先插入主键行，避免空范围锁竞争。
    private Map<String,Object> state(long game){
        try{
            if(writing())store.jdbc().update("INSERT IGNORE INTO game_public_state(game_id,operation_seq,state_json) VALUES(?,0,?)",game,json(Map.of("current",Map.of(),"flows",Map.of())));
            var row=store.optional("SELECT * FROM game_public_state WHERE game_id=?"+(writing()?" FOR UPDATE":""),game);
            long seq=top(game);
            if(row==null){if(seq!=0)throw schema("公共流程状态缺失");return new LinkedHashMap<>(Map.of("current",new LinkedHashMap<>(),"flows",new LinkedHashMap<>()));}
            if(n(row,"operation_seq")!=seq)throw schema("公共状态与游标不一致");
            return object(row.get("state_json"));
        }catch(org.springframework.jdbc.BadSqlGrammarException missing){throw schema("公共轮询状态表未安装");}
    }
    @SuppressWarnings("unchecked") private Map<String,Object> flows(Map<String,Object> db){return (Map<String,Object>)db.get("flows");}
    @SuppressWarnings("unchecked") private Map<String,Object> currents(Map<String,Object> db){return (Map<String,Object>)db.get("current");}
    private Map<String,Object> current(Map<String,Object> db,long actor){Object id=currents(db).get(Long.toString(actor));return id==null?null:byId(db,id.toString());}
    private Map<String,Object> byId(Map<String,Object> db,String id){Object f=id==null?null:flows(db).get(id);return f==null?null:object(f);}
    private Map<String,Object> byCheck(Map<String,Object> db,long id){return flows(db).values().stream().map(EngineStore::object).filter(f->n(f,"checkId")==id).max(Comparator.comparingLong(f->n(f,"lastOperationSeq"))).orElse(null);}
    private Map<String,Object> byQuest(Map<String,Object> db,long actor,long instance){return flows(db).values().stream().map(EngineStore::object).filter(f->n(f,"actorPlayerId")==actor && (n(f,"playerQuestId")==instance || relatedQuests(f).contains(instance)) && f.get("checkId")!=null).max(Comparator.comparingLong(f->n(f,"lastOperationSeq"))).orElse(null);}
    private Map<String,Object> byReward(Map<String,Object> db,long actor,long reward){var c=current(db,actor);if(c!=null && ids(c).contains(reward))return c;return flows(db).values().stream().map(EngineStore::object).filter(f->n(f,"actorPlayerId")==actor && ids(f).contains(reward)).max(Comparator.comparingLong(f->n(f,"lastOperationSeq"))).orElse(null);}
    private List<Long> ids(Map<String,Object> f){return f.get("_rewardIds") instanceof List<?> list?list.stream().map(x->((Number)x).longValue()).toList():List.of();}
    private List<Long> relatedQuests(Map<String,Object> f){return f.get("_relatedQuestIds") instanceof List<?> list?list.stream().map(x->((Number)x).longValue()).toList():List.of();}
    private Map<String,Object> newFlow(long game,long actor,String action,Map<String,Object> db){
        var f=new LinkedHashMap<String,Object>();f.put("flowId",UUID.randomUUID().toString());f.put("actorPlayerId",actor);f.put("actionType",action);f.put("turnSeq",n(store.one("SELECT current_turn_seq FROM game_session WHERE id=? FOR UPDATE",game),"current_turn_seq"));f.put("displayOpen",true);f.put("_rewardIds",new ArrayList<Long>());
        select(db,f);return f;
    }
    private void select(Map<String,Object> db,Map<String,Object> f){var old=current(db,n(f,"actorPlayerId"));if(old!=null && old!=f)old.put("displayOpen",false);flows(db).put(s(f,"flowId"),f);currents(db).put(Long.toString(n(f,"actorPlayerId")),s(f,"flowId"));}
    private void save(long game,Map<String,Object> db,long seq){store.changed("UPDATE game_public_state SET operation_seq=?,state_json=? WHERE game_id=?",seq,json(db),game);}
    private void prune(long game,Map<String,Object> db){
        var keep=new HashSet<>(currents(db).values());var latestQuest=new HashMap<Long,Map<String,Object>>();
        for(Object item:flows(db).values()){
            var f=object(item);
            if(ids(f).stream().anyMatch(id->store.optional("SELECT id FROM game_pending_reward WHERE game_id=? AND id=? AND status='PENDING'",game,id)!=null))keep.add(f.get("flowId"));
            var instances=new HashSet<>(relatedQuests(f));if(f.get("playerQuestId") instanceof Number q)instances.add(q.longValue());
            for(long instance:instances)if(store.optional("SELECT id FROM player_quest WHERE game_id=? AND id=? AND status IN('IN_PROGRESS','READY_TO_SUBMIT','READY_TO_SETTLE')",game,instance)!=null){var old=latestQuest.get(instance);if(old==null || n(f,"lastOperationSeq")>n(old,"lastOperationSeq"))latestQuest.put(instance,f);}
        }
        latestQuest.values().forEach(f->keep.add(f.get("flowId")));flows(db).keySet().removeIf(id->!keep.contains(id));
    }
    public Marker marker(long game){long seq=top(game);return new Marker(game,seq,cursor(game,seq));}
    public Snapshot snapshotInternal(long game){
        var db=state(game);long seq=top(game);var visible=new LinkedHashMap<String,Object>();
        for(var e:currents(db).entrySet()){
            var f=byId(db,e.getValue().toString());if(f==null)throw schema("当前流程指针损坏");
            var out=PublicOperationProjector.pick(f,"flowId","actorPlayerId","actionType","phase","displayOpen","invalidatedReason","lastOperationSeq");
            if(Boolean.TRUE.equals(f.get("displayOpen"))){
                out.putAll(PublicOperationProjector.pick(f,"preview","target","checkId","check","result","rewardOutcomes","parentFlowId","theft"));
                out.put("rewards",ids(f).stream().map(id->projector.reward(game,id)).filter(Objects::nonNull).toList());
            }
            visible.put(e.getKey(),out);
        }
        var view=new LinkedHashMap<String,Object>();view.put("flows",visible);
        var head=store.optional("SELECT id,source_type FROM game_pending_reward WHERE game_id=? AND status='PENDING' ORDER BY queue_seq,id LIMIT 1"+(writing()?" FOR UPDATE":""),game);
        if(head!=null && "OPENING_SKILL".equals(s(head,"source_type")) && "RUNNING".equals(s(store.one("SELECT status FROM game_session WHERE id=?",game),"status")))view.put("pendingPublicReward",projector.reward(game,n(head,"id")));
        return new Snapshot(game,seq,cursor(game,seq),view);
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ) public Snapshot snapshot(long game,String auth){authorize(game,auth);return snapshotInternal(game);}
    public void theft(long game,long actor,String type,Map<String,Object> theft,Map<String,Object> details){
        if(!writing())throw new IllegalStateException("偷窃公共记录必须处于原事务");var db=state(game);String id=s(theft,"flowId");var f=byId(db,id);
        if(f==null){f=new LinkedHashMap<>();f.put("flowId",id);f.put("actorPlayerId",n(theft,"attackerPlayerId"));f.put("actionType","STEAL");f.put("displayOpen",true);f.put("turnSeq",n(store.one("SELECT current_turn_seq FROM game_session WHERE id=?",game),"current_turn_seq"));}
        f.put("phase",s(theft,"status"));f.put("theft",theft);select(db,f);
        var rewards=new ArrayList<Long>();for(String key:List.of("selectionRewardId","receivedRewardId"))if(theft.get(key) instanceof Number number)rewards.add(number.longValue());f.put("_rewardIds",rewards);
        var payload=new LinkedHashMap<String,Object>();payload.put("theft",theft);payload.putAll(PublicOperationProjector.pick(details,"socialSpent"));
        if(details.get("skill") instanceof Map<?,?> skill)payload.put("skill",projector.skill(game,actor,object(skill)));
        if("THEFT_CANCELLED".equals(type)){f.put("displayOpen",false);f.put("invalidatedReason","CANCELLED");}
        append(game,actor,id,type,GameOperationEventScope.current().origin(),payload,db,f,null,null);
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Page page(long game,String from,int limit,String auth){
        authorize(game,auth);if(limit<1 || limit>100)throw new BusinessException(ErrorCode.PUBLIC_CURSOR_INVALID);
        long after=parse(game,from),seq=top(game);if(after>seq)throw new BusinessException(ErrorCode.PUBLIC_CURSOR_INVALID);
        if(after>0 && store.optional("SELECT operation_seq FROM game_public_operation WHERE game_id=? AND operation_seq=?",game,after)==null)throw new BusinessException(ErrorCode.PUBLIC_CURSOR_EXPIRED);
        var rows=store.rows("SELECT * FROM game_public_operation WHERE game_id=? AND operation_seq>? AND operation_seq<=? ORDER BY operation_seq LIMIT ?",game,after,seq,limit+1);
        long expected=after;for(var row:rows)if(n(row,"operation_seq")!=++expected)throw new BusinessException(ErrorCode.PUBLIC_CURSOR_EXPIRED);
        boolean more=rows.size()>limit;if(more)rows=new ArrayList<>(rows.subList(0,limit));
        long next=rows.isEmpty()?after:n(rows.get(rows.size()-1),"operation_seq");
        return new Page(game,cursor(game,next),rows.stream().map(this::dto).toList(),more);
    }
    private long parse(long game,String value){if(value==null || value.isBlank())return 0;if(!value.matches("[1-9][0-9]*:[0-9]+"))throw new BusinessException(ErrorCode.PUBLIC_CURSOR_INVALID);try{var p=value.split(":");if(Long.parseLong(p[0])!=game)throw new BusinessException(ErrorCode.PUBLIC_CURSOR_INVALID);return Long.parseLong(p[1]);}catch(NumberFormatException bad){throw new BusinessException(ErrorCode.PUBLIC_CURSOR_INVALID);}}
    @Transactional public PreviewReceipt open(long game,PreviewRequest r,String auth){
        lock(game);long actor=authorize(game,auth);String key="OPEN:"+id(r.requestId()),hash=hash(r);var replay=replay(game,actor,key,hash);if(replay!=null)return receipt(game,replay,true);
        var phase=store.state(game);if(n(phase,"current_player_id")!=actor || !"MIDDLE".equals(s(phase,"phase")) || s(phase,"paused_reason")!=null || !"RUNNING".equals(s(store.one("SELECT status FROM game_session WHERE id=?",game),"status")))throw new BusinessException(ErrorCode.GAME_PHASE_BLOCKED);
        if(!CHECK_ACTIONS.contains(r.actionType()) || r.attributeType()!=null && !Set.of("STRENGTH","SPEED","SOCIAL","CHARM","MAGIC","MIND").contains(r.attributeType()))throw new BusinessException(ErrorCode.PARAM_INVALID);
        for(Long n:Arrays.asList(r.questId(),r.playerQuestId(),r.targetCellId()))if(n!=null && n<=0)throw new BusinessException(ErrorCode.PARAM_INVALID);
        var db=state(game);var active=store.optional("SELECT * FROM pending_game_check WHERE game_id=? AND player_id=? AND status='WAITING_ROLL' FOR UPDATE",game,actor);
        if(active!=null && !matches(r.actionType(),target(r),active))throw new BusinessException(ErrorCode.CHECK_ROLL_PENDING);
        var previous=current(db,actor);
        boolean recoveringRewards=previous!=null && ids(previous).stream().anyMatch(x->projector.reward(game,x)!=null);
        if(active==null && recoveringRewards && (!Objects.equals(previous.get("actionType"),r.actionType()) || !targetCompatible(target(r),object(previous.getOrDefault("target",Map.of())))))throw new BusinessException(ErrorCode.GAME_PHASE_BLOCKED,"请先恢复当前关联奖励流程");
        var f=newFlow(game,actor,r.actionType(),db);f.put("target",target(r));var payload=new LinkedHashMap<String,Object>();
        if(active!=null){attach(game,f,active);f.put("phase","CHECK_PREPARED");payload.put("resumed",true);payload.put("check",f.get("check"));}
        // 只有真实待处理的关联奖励需要延续结果；新判定预览不得按同回合或同属性继承旧结果。
        else if(recoveringRewards){
            f.putAll(PublicOperationProjector.pick(previous,"checkId","playerQuestId","check","result","rewardOutcomes","_relatedQuestIds","_rewardIds"));previous.put("_rewardIds",List.of());f.put("phase","RESULT");f.put("parentFlowId",previous.get("flowId"));payload.put("resumed",true);payload.put("result",f.get("result"));payload.put("check",f.get("check"));payload.put("rewards",ids(f).stream().map(id->projector.reward(game,id)).filter(Objects::nonNull).toList());
        }else{var p=safePreview(checks.getObject().preview(game,r.actionType(),r.questId(),r.playerQuestId(),r.targetCellId(),r.attributeType(),auth));f.put("phase","PREVIEW");f.put("preview",p);payload.put("preview",p);}
        var row=append(game,actor,s(f,"flowId"),"PREVIEW_OPENED","PLAYER",payload,db,f,key,hash);return receipt(game,row,true);
    }
    @Transactional public PreviewReceipt close(long game,CloseRequest r,String auth){
        lock(game);long actor=authorize(game,auth);String key="CLOSE:"+id(r.requestId()),hash=hash(r);var replay=replay(game,actor,key,hash);if(replay!=null)return receipt(game,replay,!"PREVIEW_CLOSE_IGNORED".equals(s(replay,"operation_type")));
        try{UUID.fromString(r.flowId());}catch(RuntimeException invalid){throw new BusinessException(ErrorCode.PARAM_INVALID);}
        var db=state(game);var owned=byId(db,r.flowId());if(owned!=null && n(owned,"actorPlayerId")!=actor)throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED);
        if(owned==null){var old=store.optional("SELECT actor_player_id FROM game_public_operation WHERE game_id=? AND flow_id=? ORDER BY operation_seq LIMIT 1",game,r.flowId());if(old!=null && n(old,"actor_player_id")!=actor)throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED);}
        var f=current(db,actor);boolean changed=f!=null && r.flowId().equals(f.get("flowId")) && Boolean.TRUE.equals(f.get("displayOpen"));
        if(changed){f.put("displayOpen",false);f.put("invalidatedReason","CLOSED");}
        var row=append(game,actor,r.flowId(),changed?"PREVIEW_CLOSED":"PREVIEW_CLOSE_IGNORED","PLAYER",Map.of("reason",changed?"CLOSED":"STALE_OR_CLOSED"),db,changed?f:null,key,hash);return receipt(game,row,changed);
    }
    private PreviewReceipt receipt(long game,Map<String,Object> row,boolean changed){long seq=n(row,"operation_seq");return new PreviewReceipt(s(row,"flow_id"),changed,seq,cursor(game,seq));}
    private Map<String,Object> target(PreviewRequest r){var t=new LinkedHashMap<String,Object>();if(r.questId()!=null)t.put("questId",r.questId());if(r.playerQuestId()!=null)t.put("playerQuestId",r.playerQuestId());if(r.targetCellId()!=null)t.put("targetCellId",r.targetCellId());if(r.attributeType()!=null)t.put("attributeType",r.attributeType());return t;}
    private boolean targetCompatible(Map<String,Object> requested,Map<String,Object> saved){return requested.entrySet().stream().allMatch(e->Objects.equals(e.getValue(),saved.get(e.getKey())) || e.getValue() instanceof Number a && saved.get(e.getKey()) instanceof Number b && a.longValue()==b.longValue());}
    private boolean matches(String action,Map<String,Object> target,Map<String,Object> c){if(!Objects.equals(action,c.get("action_type")))return false;var saved=new LinkedHashMap<String,Object>();saved.put("questId",c.get("quest_id"));saved.put("playerQuestId",c.get("player_quest_id"));saved.put("attributeType",c.get("attribute_type"));try{if(c.get("preparation_json")!=null)saved.put("targetCellId",object(c.get("preparation_json")).get("requestedTargetCellId"));}catch(RuntimeException ignored){}return targetCompatible(target,saved);}
    private Map<String,Object> safePreview(Map<String,Object> p){
        var out=PublicOperationProjector.pick(p,"actionType","businessType","socialCost","speedCost","difficulty","modifier","attributeType","attributeValue","requiresAttributeSelection","canStart","unavailableReasonCode","unavailableReason","questId","playerQuestId","content");
        out.put("title",switch(Objects.toString(p.get("actionType"),"")){case "WORK"->"打工判定";case "DRAW_PARTNER_OFFER"->"伙伴招募判定";case "MOVE_ONE_STEP"->"森林方向骰";default->"任务判定";});
        if(p.get("rule") instanceof Map<?,?> rule)out.put("rule",PublicOperationProjector.pick(object(rule),"attribute_type","social_cost","difficulty","reward_coins","required_cell_tag"));
        if(p.get("attributeOptions") instanceof List<?> options)out.put("attributeOptions",options.stream().map(x->PublicOperationProjector.pick(object(x),"attributeType","attributeValue","canSelect","unavailableReason")).toList());
        if(p.get("movement") instanceof Map<?,?> m)out.put("movement",PublicOperationProjector.pick(object(m),"fromCellId","requestedTargetCellId","directionIndex","costSpeed","costCoins"));return out;
    }
    private void attach(long game,Map<String,Object> f,Map<String,Object> c){var target=new LinkedHashMap<String,Object>();if(c.get("quest_id")!=null)target.put("questId",c.get("quest_id"));if(c.get("player_quest_id")!=null)target.put("playerQuestId",c.get("player_quest_id"));if(c.get("attribute_type")!=null)target.put("attributeType",c.get("attribute_type"));try{var p=object(c.get("preparation_json"));if(p.get("requestedTargetCellId")!=null)target.put("targetCellId",p.get("requestedTargetCellId"));}catch(RuntimeException damaged){}f.put("target",target);f.put("checkId",n(c,"id"));if(c.get("player_quest_id")!=null)f.put("playerQuestId",n(c,"player_quest_id"));f.put("check",projector.check(game,n(c,"id")));f.put("actionType",s(c,"action_type"));f.put("turnSeq",n(c,"turn_seq"));}
    private Map<String,Object> ensureCheck(long game,long actor,long id,Map<String,Object> db){
        var c=store.optional("SELECT * FROM pending_game_check WHERE game_id=? AND player_id=? AND id=? FOR UPDATE",game,actor,id);
        if(c==null || !CHECK_ACTIONS.contains(s(c,"action_type")))return null;
        var f=byCheck(db,id);if(f==null){var preview=current(db,actor);if(preview!=null && "PREVIEW".equals(preview.get("phase")) && matches(s(preview,"actionType"),object(preview.getOrDefault("target",Map.of())),c))f=preview;else f=newFlow(game,actor,s(c,"action_type"),db);}
        attach(game,f,c);return f;
    }
    private void bind(long game,long actor,Map<String,Object> db,Map<String,Object> f){if(f==null)return;GameOperationEventScope.current().bindPublicFlow(actor,s(f,"flowId"));save(game,db,top(game));}
    @Transactional(propagation=Propagation.MANDATORY) public void bindCheck(long game,long actor,long id){lock(game);var db=state(game);bind(game,actor,db,ensureCheck(game,actor,id,db));}
    @Transactional(propagation=Propagation.MANDATORY) public void bindAction(long game,long actor,String action,Map<String,Object> payload){
        if(!Set.of("SUBMIT_QUEST","RECRUIT_PARTNER","RECRUIT_PARTNER_FROM_OFFER","RESOLVE_TURN_START_EFFECT").contains(action))return;
        lock(game);var db=state(game);Map<String,Object> f=null;
        if("SUBMIT_QUEST".equals(action) && payload.get("playerQuestId") instanceof Number q){
            f=byQuest(db,actor,q.longValue());
            if(f==null){var c=store.optional("SELECT id FROM pending_game_check WHERE game_id=? AND player_id=? AND player_quest_id=? AND status='COMPLETED' ORDER BY id DESC LIMIT 1",game,actor,q.longValue());if(c!=null)f=ensureCheck(game,actor,n(c,"id"),db);}
        }else{var head=store.optional("SELECT id FROM game_pending_reward WHERE game_id=? AND player_id=? AND status='PENDING' ORDER BY queue_seq,id LIMIT 1",game,actor);if(head!=null)f=byReward(db,actor,n(head,"id"));}
        if(f!=null && (!Boolean.TRUE.equals(f.get("displayOpen")) || n(f,"turnSeq")!=n(store.one("SELECT current_turn_seq FROM game_session WHERE id=?",game),"current_turn_seq") || current(db,actor)!=f)){
            var previous=f;f=newFlow(game,actor,s(previous,"actionType"),db);f.putAll(PublicOperationProjector.pick(previous,"checkId","playerQuestId","check","result","rewardOutcomes","target","_relatedQuestIds","_rewardIds"));previous.put("_rewardIds",List.of());f.put("parentFlowId",previous.get("flowId"));f.put("phase","RESULT");
        }
        bind(game,actor,db,f);
    }
    private Map<String,Object> bound(Map<String,Object> db,long actor){var scope=GameOperationEventScope.current();return scope==null?null:byId(db,scope.publicFlowId(actor));}
    private void linkRecruitQuestUpdates(long game,long actor){
        var scope=GameOperationEventScope.current();if(scope==null || scope.questUpdates().isEmpty())return;
        var db=state(game);var f=bound(db,actor);if(f==null)return;
        var linked=new LinkedHashSet<>(relatedQuests(f));boolean changed=false;
        for(var update:scope.questUpdates()){
            // 只关联本次招募事实真正消费推进的本人实例，不按任务编号或响应列表猜测。
            var instance=store.optional("SELECT q.id FROM player_quest q WHERE q.id=? AND q.game_id=? AND q.player_id=? AND EXISTS (SELECT 1 FROM quest_event_consumption c JOIN game_event_log e ON e.id=c.event_id WHERE c.player_quest_id=q.id AND e.game_id=? AND e.player_id=? AND e.operation_id=? AND e.event_type='PARTNER_RECRUITED')",update.getPlayerQuestId(),game,actor,game,actor,scope.operationId());
            if(instance!=null)changed|=linked.add(n(instance,"id"));
        }
        if(changed){f.put("_relatedQuestIds",new ArrayList<>(linked));save(game,db,top(game));}
    }
    @Transactional(propagation=Propagation.MANDATORY) public void capture(long game,long actor,String kind,String origin,Long checkId,Object receipt){
        lock(game);
        if(Set.of("CONNECTION_CHANGED","SYSTEM_ADVANCE").contains(kind)){invalidate(game);return;}
        var data=receipt==null?Map.<String,Object>of():object(json(receipt));String action=s(data,"actionType");
        boolean submit="ACTION_RESOLVED".equals(kind) && "SUBMIT_QUEST".equals(action);
        if(checkId!=null && Set.of("CHECK_RESOLVED","SYSTEM_TERMINAL").contains(kind)){
            var source=store.optional("SELECT business_type FROM pending_game_check WHERE game_id=? AND player_id=? AND id=?",game,actor,checkId);
            // 额外招募只延续原候选的领奖/任务关联，不扩展新的公开骰窗。
            if(source!=null && "PARTNER_METHOD".equals(s(source,"business_type"))){linkRecruitQuestUpdates(game,actor);invalidate(game);return;}
        }
        if("ACTION_RESOLVED".equals(kind)){if(!submit){
            if(Set.of("RECRUIT_PARTNER","RECRUIT_PARTNER_FROM_OFFER","RESOLVE_TURN_START_EFFECT").contains(Objects.toString(action,""))){linkRecruitQuestUpdates(game,actor);invalidate(game);}
            else if("END_TURN".equals(action))invalidate(game);
            return;
        }}
        if("SKILL_USED".equals(kind)){
            String effect=com.ariaplume.es.game.engine.skill.CharacterSkillHandler.effect(store,game,actor);
            if(Set.of("CHARACTER_YE_LING_EXTRA_TURN_PENDING",com.ariaplume.es.game.engine.resource.EngineCharacterRules.TURBID).contains(effect)){character(game,actor,"SKILL_USED",object(data.get("characterSkill")));return;}
            if(com.ariaplume.es.game.engine.resource.EngineCharacterRules.ORANGE.equals(effect))return;
        }
        var db=state(game);var f=checkId==null?bound(db,actor):ensureCheck(game,actor,checkId,db);
        if("SKILL_USED".equals(kind)){
            var character=store.admitted(game,com.ariaplume.es.game.engine.resource.ResourceKind.CHARACTER,n(store.player(game,actor),"initial_character_id"));
            String effect=s(character,"skill_effect_id");
            if(!Set.of("CHARACTER_HONG_FANG_SET_DICE_6",com.ariaplume.es.game.engine.resource.EngineCharacterRules.CHANCE).contains(effect) || checkId==null)return;
            var payload=new LinkedHashMap<String,Object>();payload.put("skill",projector.skill(game,actor,PublicOperationProjector.pick(character,"skill_name","skill_text","skill_effect_id")));payload.put("effect",Map.of("affectsCurrentRoll",true,"appliesTo","CURRENT_ROLL","status","APPLIED"));
            // 道具判定只公开已发动的技能和本人的当前轮次，不创建整套骰窗流程。
            payload.put("check",f==null?PublicOperationProjector.pick(projector.check(game,checkId),"checkId","authorization_round","currentRoll"):f.get("check"));
            if(f==null){independent(game,actor,kind,payload);return;}
            append(game,actor,s(f,"flowId"),kind,origin,payload,db,f,null,null);return;
        }
        if("REROLL_AUTHORIZED".equals(kind)){
            var payload=PublicOperationProjector.pick(data,"socialSpent");payload.put("skill",projector.skill(game,actor,object(data.get("skill"))));
            payload.put("check",f==null?PublicOperationProjector.pick(projector.check(game,checkId),"checkId","authorization_round","diceState"):f.get("check"));
            if(f==null)independent(game,actor,kind,payload);else append(game,actor,s(f,"flowId"),kind,origin,payload,db,f,null,null);return;
        }
        if(f==null)return;
        var payload=projector.result(receipt==null?Map.of():receipt);var scope=GameOperationEventScope.current();
        if(scope!=null && scope.matches(game,scope.operationId())){
            if(!scope.deckDraws(actor).isEmpty())payload.put("deckDraws",projector.publicDraws(scope.deckDraws(actor)));
            var associated=ids(f);payload.put("pendingRewardsCreated",scope.createdRewardIds(actor).stream().filter(associated::contains).map(id->PublicOperationProjector.pick(projector.reward(game,id),"rewardId","kind","sourceType","sourceId","claimCount")).toList());
            var linked=new LinkedHashSet<>(relatedQuests(f));
            for(var update:scope.questUpdates())if(store.optional("SELECT id FROM player_quest WHERE game_id=? AND player_id=? AND id=?",game,actor,update.getPlayerQuestId())!=null)linked.add(update.getPlayerQuestId());
            f.put("_relatedQuestIds",new ArrayList<>(linked));
        }
        if(checkId!=null)payload.put("check",f.get("check"));
        if("CHECK_PREPARED".equals(kind)){f.put("phase","CHECK_PREPARED");var c=store.one("SELECT social_cost,business_type FROM pending_game_check WHERE id=? AND game_id=?",checkId,game);payload.put("baseCost",Map.of("social",n(c,"social_cost"),"speed","FOREST_MOVE".equals(s(c,"business_type"))?1:0));}
        else if(Set.of("CHECK_RESOLVED","SYSTEM_TERMINAL").contains(kind) || submit){
            f.put("phase","RESULT");var result=new LinkedHashMap<>(object(f.getOrDefault("result",Map.of())));result.putAll(payload);f.put("result",result);select(db,f);
        }else if("CHECK_CANCELLED".equals(kind)){f.put("phase","CANCELLED");f.put("displayOpen",false);f.put("invalidatedReason","CANCELLED");}
        else f.put("phase","CHECK_PREPARED");
        append(game,actor,s(f,"flowId"),submit?"QUEST_REWARD_SETTLED":kind,origin,payload,db,f,null,null);invalidate(game);
    }
    @Transactional(propagation=Propagation.MANDATORY) public void revealed(long game,long actor,long rewardId){
        lock(game);var db=state(game);var f=bound(db,actor);
        var reward=projector.reward(game,rewardId);if(reward==null)return;
        if("OPENING_SKILL".equals(s(reward,"sourceType"))){character(game,actor,"OPENING_SKILL",Map.of("rewardId",rewardId,"requestedCount",3));independent(game,actor,"CANDIDATES_REVEALED",Map.of("reward",reward));return;}
        if(f==null)return;
        var ids=new ArrayList<>(ids(f));ids.add(rewardId);f.put("_rewardIds",ids);select(db,f);
        append(game,actor,s(f,"flowId"),"CANDIDATES_REVEALED",origin(),Map.of("reward",reward),db,f,null,null);
    }
    @Transactional(propagation=Propagation.MANDATORY) public void reward(long game,long actor,long rewardId,String kind,Map<String,Object> selected,boolean abandoned,Object payment){
        lock(game);var db=state(game);var f=byReward(db,actor,rewardId);var row=store.one("SELECT source_type,source_id FROM game_pending_reward WHERE game_id=? AND id=?",game,rewardId);boolean opening="OPENING_SKILL".equals(s(row,"source_type"));if(f==null && !opening)return;
        var payload=new LinkedHashMap<String,Object>();payload.put("rewardId",rewardId);payload.put("kind",kind);payload.put("claimCount",abandoned?0:1);payload.put("actualGains",List.of());
        if(selected!=null){var choice=projector.candidate(game,kind,selected);String table="ITEM".equals(kind)?"game_item_card":"PARTNER".equals(kind)?"game_partner_card":null;
            String column="ITEM".equals(kind)?"player_item_id":"player_partner_id";if(table!=null){var card=store.one("SELECT "+column+" FROM "+table+" WHERE game_id=? AND id=?",game,n(selected,"cardId"));if(card.get(column)==null)throw schema("实际领取实例缺失");choice.put("ITEM".equals(kind)?"playerItemId":"playerPartnerId",card.get(column));}
            payload.put("selected",choice);
            if("PARTNER_QUEST_CHOICE".equals(s(row,"source_type"))){
                String type=s(selected,"candidateSource");
                if("PARTNER".equals(type))choice.put("playerPartnerId",store.one("SELECT player_partner_id FROM game_partner_card WHERE game_id=? AND id=?",game,n(selected,"cardId")).get("player_partner_id"));
                payload.put("actualGains",List.of(Map.of("type","TREASURE_QUEST".equals(type)?"QUEST":type,
                        "quantity","PRESTIGE".equals(type)?n(selected,"prestige"):1,"content",choice)));
            }else payload.put("actualGains",List.of(Map.of("type",kind,"quantity",1,"content",choice)));
        }
        if(payment!=null)payload.put("payment",projector.payment(payment));
        if(opening){payload.put("sourceType","OPENING_SKILL");payload.put("sourceId",n(row,"source_id"));independent(game,actor,abandoned?"REWARD_ABANDONED":"REWARD_CLAIMED",payload);return;}
        var outcomes=new ArrayList<Object>((List<?>)f.getOrDefault("rewardOutcomes",List.of()));outcomes.add(payload);f.put("rewardOutcomes",outcomes);select(db,f);
        append(game,actor,s(f,"flowId"),abandoned?"REWARD_ABANDONED":"REWARD_CLAIMED",origin(),payload,db,f,null,null);
    }
    private String origin(){var scope=GameOperationEventScope.current();return scope==null?"SYSTEM":scope.origin();}
    // 独立事实不选择、创建或关闭任何流程；只在原对局事务内推进公共水位。
    private void independent(long game,long actor,String type,Map<String,Object> payload){lock(game);var db=state(game);append(game,actor,null,type,origin(),payload,db,null,null,null);}
    public void character(long game,long actor,String stage,Map<String,Object> effect){
        var c=store.admitted(game,com.ariaplume.es.game.engine.resource.ResourceKind.CHARACTER,n(store.player(game,actor),"initial_character_id"));
        var safe=PublicOperationProjector.pick(effect,"rewardId","attributeType","amount","speedGranted","socialGranted","loadBonus","heldCount","loadCapacity","rawPrestige","comparisonScore","remainingUses","playerItemId","itemId","gameItemCardId","originalCategory","effectiveCategory","expiresPersonalTurn","extraTurnId","requestedCount","fromCellId","targetCellId","costSpeed","costCoins","coinsGranted","coinsAfter","presentationOrder");
        if(com.ariaplume.es.game.engine.resource.EngineCharacterRules.TURBID.equals(s(c,"skill_effect_id")) && effect.get("playerItemId") instanceof Number item){var target=store.one("SELECT item_id,item_card_id FROM player_item WHERE game_id=? AND player_id=? AND id=?",game,actor,item.longValue());safe.put("itemId",n(target,"item_id"));safe.put("gameItemCardId",n(target,"item_card_id"));}
        independent(game,actor,"CHARACTER_EFFECT_APPLIED",Map.of("skill",projector.skill(game,actor,PublicOperationProjector.pick(c,"skill_effect_id","skill_name")),"stage",stage,"effect",safe));
    }
    public void partner(long game,long actor,String code,String effectId,Map<String,Object> effect){
        var c=store.configs(game,com.ariaplume.es.game.engine.resource.ResourceKind.PARTNER,true).stream().filter(p->code.equals(s(p,"partner_code"))).findFirst().orElseThrow(()->schema("伙伴生效来源缺少本局副本"));
        // 这里审计已经执行的事实，不以展示层的旧runtime_enabled标记重新决定技能资格。
        var skill=store.configs(game,com.ariaplume.es.game.engine.resource.ResourceKind.PARTNER_SKILL,false).stream().filter(p->n(p,"partner_id")==n(c,"id") && effectId.equals(s(p,"effect_id"))).findFirst().or(()->com.ariaplume.es.game.engine.review.team.TeamBorrowing.presentationRule(store,game,actor,code,effectId,n(effect,"playerPartnerId"))).orElseThrow(()->schema("伙伴生效技能缺少本局副本"));
        var safe=PublicOperationProjector.pick(effect,"checkId","rewardId","offerId","playerQuestId","questId","partnerId","playerPartnerId","conditionIndex","coinsGranted","prestigeSaved","actualCount","baseRequestedCount","requestedCount","speedGranted","socialGranted","personalTurnNo");
        independent(game,actor,"PARTNER_EFFECT_APPLIED",Map.of("skill",projector.skill(game,actor,Map.of("sourceType","PARTNER","sourceId",n(c,"id"),"skill_effect_id",effectId,"skill_name",projector.skillName(skill))),"effect",safe));
    }
    public void questAccepted(long game,long actor,Map<String,Object> offer,long card,long instance,boolean orange){
        if(orange)character(game,actor,"QUEST_ACCEPTED",Map.of());
        long quest=n(offer,"quest_id");var payload=PublicOperationProjector.pick(offer,"slot_no");payload.put("slotNo",n(offer,"slot_no"));payload.remove("slot_no");payload.put("offerId",n(offer,"id"));payload.put("questId",quest);payload.put("gameQuestCardId",card);payload.put("playerQuestId",instance);payload.put("source",orange?"ORANGE_FEATHER_SKILL":"PUBLIC_QUEST_BOARD");payload.put("card",projector.face(game,com.ariaplume.es.game.engine.resource.ResourceKind.QUEST,quest));
        independent(game,actor,"PUBLIC_QUEST_ACCEPTED",payload);
    }
    public void purchased(long game,long actor,Map<String,Object> original,long instance,boolean reserved){
        long item=n(original,"item_id");var payload=new LinkedHashMap<String,Object>();payload.put("source",reserved?"TELESCOPE_RESERVED":"PUBLIC_SHOP");payload.put(reserved?"reservedItemId":"shelfSlotId",n(original,"id"));if(!reserved)payload.put("slotNo",n(original,"slot_no"));payload.put("gameItemCardId",n(original,"item_card_id"));payload.put("itemId",item);payload.put("playerItemId",instance);payload.put("card",projector.face(game,com.ariaplume.es.game.engine.resource.ResourceKind.ITEM,item));
        independent(game,actor,"SHOP_ITEM_PURCHASED",payload);
    }
    @Transactional(propagation=Propagation.MANDATORY) public void ended(long game,Long actor,String origin){lock(game);invalidate(game);}
    private void invalidate(long game){
        var db=state(game);var session=store.one("SELECT status,current_turn_seq FROM game_session WHERE id=? FOR UPDATE",game);var phase=store.one("SELECT * FROM game_engine_state WHERE game_id=? FOR UPDATE",game);
        for(Object id:new ArrayList<>(currents(db).values())){
            var f=byId(db,id.toString());if(f==null || !Boolean.TRUE.equals(f.get("displayOpen")))continue;
            var p=store.optional("SELECT is_connected FROM game_player WHERE game_id=? AND id=? FOR UPDATE",game,n(f,"actorPlayerId"));
            String reason=!"RUNNING".equals(s(session,"status"))?"GAME_ENDED":p==null || n(p,"is_connected")==0?"DISCONNECTED":n(f,"turnSeq")!=n(session,"current_turn_seq") || n(f,"actorPlayerId")!=n(phase,"current_player_id")?"TURN_CHANGED":null;
            if(reason!=null){f.put("displayOpen",false);f.put("invalidatedReason",reason);append(game,n(f,"actorPlayerId"),s(f,"flowId"),"FLOW_TERMINATED","SYSTEM",Map.of("reason",reason),db,f,null,null);}
        }
    }
    private String id(String value){if(value==null || value.isBlank() || value.length()>96)throw new BusinessException(ErrorCode.PARAM_INVALID);return value;}
    private String hash(Object value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json(value).getBytes(StandardCharsets.UTF_8)));}catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}}
    private Map<String,Object> replay(long game,long actor,String key,String hash){var row=store.optional("SELECT * FROM game_public_operation WHERE game_id=? AND actor_player_id=? AND dedup_key=?",game,actor,key);if(row!=null && !hash.equals(s(row,"request_hash")))throw new BusinessException(ErrorCode.REQUEST_ID_CONFLICT);return row;}
    private Map<String,Object> append(long game,Long actor,String flow,String kind,String origin,Map<String,Object> payload,Map<String,Object> db,Map<String,Object> changed,String key,String hash){
        if(!writing())throw new IllegalStateException("公共操作必须处于原写事务");
        store.changed("UPDATE game_session SET public_operation_seq=public_operation_seq+1,updated_at=updated_at WHERE id=?",game);
        long seq=n(store.one("SELECT public_operation_seq FROM game_session WHERE id=? FOR UPDATE",game),"public_operation_seq");
        if(changed!=null){changed.put("lastOperationSeq",seq);payload=new LinkedHashMap<>(payload);payload.put("displayOpen",changed.get("displayOpen"));}
        var scope=GameOperationEventScope.current();if(scope!=null){payload=new LinkedHashMap<>(payload);payload.put("operationGroupId",scope.publicGroupId());payload.put("operationIndex",scope.nextPublicSequence());}
        store.changed("INSERT INTO game_public_operation(game_id,operation_seq,operation_id,flow_id,actor_player_id,operation_type,origin,dedup_key,request_hash,payload_json) VALUES(?,?,?,?,?,?,?,?,?,?)",game,seq,UUID.randomUUID().toString(),flow,actor,kind,origin,key,hash,json(payload));
        prune(game,db);save(game,db,seq);return store.one("SELECT * FROM game_public_operation WHERE game_id=? AND operation_seq=?",game,seq);
    }
    private Operation dto(Map<String,Object> r){long game=n(r,"game_id"),seq=n(r,"operation_seq");return new Operation(game,seq,cursor(game,seq),s(r,"operation_id"),s(r,"flow_id"),r.get("actor_player_id")==null?null:n(r,"actor_player_id"),s(r,"operation_type"),s(r,"origin"),object(r.get("payload_json")),time(r.get("created_at")).toString());}
}
