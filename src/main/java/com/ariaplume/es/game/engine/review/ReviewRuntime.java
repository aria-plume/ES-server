package com.ariaplume.es.game.engine.review;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.EngineStore;
import org.springframework.stereotype.Service;
import java.util.*;

// 只负责已登记模块接线，不赋予模块额外操作权限或独立事务。
@Service
public class ReviewRuntime {
    @org.springframework.beans.factory.annotation.Autowired private EngineStore store;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.check.CoordinatedChecks coordinated;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper checks;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.resource.EngineEquipmentChanges equipment;
    public Map<Long,Set<Long>> beforeChange(long game){var result=new LinkedHashMap<Long,Set<Long>>();for(var player:store.rows("SELECT id FROM game_player WHERE game_id=? ORDER BY id",game))result.put(EngineStore.n(player,"id"),equipment.snapshot(game,EngineStore.n(player,"id")));return result;}
    public void afterChange(long game,Map<Long,Set<Long>> before,long voluntary){boolean running="RUNNING".equals(EngineStore.s(store.one("SELECT status FROM game_session WHERE id=?",game),"status"));for(var entry:before.entrySet())if(entry.getKey()!=voluntary){if(running)equipment.reconcile(game,entry.getKey(),entry.getValue(),true,"PARTNER_CAPACITY_LOSS");else equipment.cleanup(game,entry.getKey(),entry.getValue());}}
    public boolean foreignCheck(long game,long player){return store.rows("SELECT id FROM pending_game_check WHERE game_id=? AND player_id<>? AND status='WAITING_ROLL'",game,player).stream().anyMatch(row->coordinated.owns(checks.selectById(EngineStore.n(row,"id"))));}
    public String actionBlock(long game,long player,String action){for(var module:ordered(game)){String reason=module.actionBlock(game,player,action);if(reason!=null)return reason;}return null;}
    public boolean waitingCheck(long game){return store.optional("SELECT id FROM pending_game_check WHERE game_id=? AND status='WAITING_ROLL' LIMIT 1",game)!=null;}
    private final org.springframework.beans.factory.ObjectProvider<ReviewModule> modules;
    private static final List<String> PHASE_ORDER=List.of("boss","contracts","economy","investigation","journey","partnerQuests","performance","questDuel","relics","steal","team","treasureQuests","trials");
    public ReviewRuntime(org.springframework.beans.factory.ObjectProvider<ReviewModule> modules){this.modules=modules;}
    private volatile List<ReviewModule> registered;
    private volatile Map<String,ReviewModule> actionIndex=Map.of();
    private synchronized List<ReviewModule> ordered(){if(registered!=null)return registered;var list=modules.orderedStream().sorted(Comparator.comparingInt((ReviewModule m)->{int order=PHASE_ORDER.indexOf(m.key());return order<0?PHASE_ORDER.size():order;}).thenComparing(ReviewModule::key)).toList();var keys=new HashSet<String>();var actions=new HashSet<String>();for(var m:list){if(m.key()==null || !keys.add(m.key()))throw new IllegalStateException("未审核模块key重复");for(String action:m.actions())if(!actions.add(action))throw new IllegalStateException("未审核行动重复登记："+action);}var index=new HashMap<String,ReviewModule>();for(var module:list)for(String action:module.actions())index.put(action,module);actionIndex=Map.copyOf(index);registered=List.copyOf(list);return registered;}
    public Set<String> moduleKeys(){var keys=new LinkedHashSet<String>();for(var m:ordered())keys.add(m.key());return Collections.unmodifiableSet(keys);}
    private List<ReviewModule> ordered(long game){return ordered(store.state(game));}
    private List<ReviewModule> ordered(Map<String,Object> state){var manifest=EngineStore.object(state.get("admission_json"));var raw=manifest.get("reviewModules");if(raw==null)return List.of();if(!(raw instanceof Collection<?> keys) || keys.stream().anyMatch(k->!(k instanceof String) || !moduleKeys().contains(k)))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"本局扩展模块清单损坏");return ordered().stream().filter(m->keys.contains(m.key())).toList();}
    private boolean enabled(long game,ReviewModule module){return ordered(game).contains(module);}
    public String actionBlock(long game,long player,String action,Map<String,Object> state){for(var module:ordered(state)){String reason=module.actionBlock(game,player,action);if(reason!=null)return reason;}return null;}
    public Set<String> actions(){ordered();return new TreeSet<>(actionIndex.keySet());}
    public boolean handles(String action){ordered();return actionIndex.containsKey(action);}
    public java.util.function.Function<String,String> actionReasons(long game,long player,Map<String,Object> state,Map<String,Object> head){
        var policies=new LinkedHashMap<ReviewModule,ReviewModule.ActionPolicy>();
        for(var m:ordered(state))policies.put(m,m.actionPolicy(game,player,head));
        return action->{
            var module=actionIndex.get(action);
            if(module!=null){
                var policy=policies.get(module);
                if(policy==null)return "本局未声明该扩展能力";
                var reason=policy.reason().apply(action);
                if(reason!=null)return reason;
            }
            for(var policy:policies.values()){
                var reason=policy.block().apply(action);
                if(reason!=null)return reason;
            }
            return null;
        };
    }
    private ReviewModule module(String action){ordered();return Optional.ofNullable(actionIndex.get(action)).orElseThrow(()->new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"未登记的本地待审行动"));}
    public String reason(long game,long player,String action){var module=module(action);return enabled(game,module)?module.reason(game,player,action):"本局未声明该扩展能力";}
    public Map<String,Object> execute(long game,long player,String action,Map<String,Object> payload){String reason=reason(game,player,action);if(reason!=null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,reason);var before=beforeChange(game);var result=module(action).execute(game,player,action,payload);afterChange(game,before,player);return result;}
    public Map<String,Object> view(long game,long player){var result=new LinkedHashMap<String,Object>();result.put("reviewStatus","UNREVIEWED_LOCAL");for(var m:ordered(game))result.put(m.key(),m.view(game,player));return result;}
    public void initialize(long game){for(var m:ordered(game))m.initialize(game);}
    public void start(long game,long player){phase(game,player,"START");}
    public void end(long game,long player){phase(game,player,"END");}
    private void phase(long game,long player,String phase){long turn=EngineStore.n(store.clock(game,player),"personal_turn_no");for(var m:ordered(game)){
        if(!"RUNNING".equals(EngineStore.s(store.one("SELECT status FROM game_session WHERE id=?",game),"status")) || waitingCheck(game) || store.optional("SELECT id FROM game_pending_reward WHERE game_id=? AND status='PENDING' LIMIT 1",game)!=null)return;
        String code="REVIEW_"+phase+":"+m.key();if(store.optional("SELECT id FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=? AND phase=? AND effect_code=? AND status='DONE'",game,player,turn,phase,code)!=null)continue;
        if(hasPhaseHook(m,phase)){var before=beforeChange(game);if("START".equals(phase))m.start(game,player);else m.end(game,player);afterChange(game,before,-1);}
        store.insert("INSERT INTO game_phase_execution(game_id,player_id,personal_turn_no,phase,effect_code,priority,status) VALUES(?,?,?,?,?,0,'DONE')",game,player,turn,phase,code);
    }}
    private boolean hasPhaseHook(ReviewModule module,String phase){try{return org.springframework.aop.support.AopUtils.getTargetClass(module).getMethod("START".equals(phase)?"start":"end",long.class,long.class).getDeclaringClass()!=ReviewModule.class;}catch(NoSuchMethodException impossible){throw new IllegalStateException(impossible);}}
    public void fact(long game,long player,String event,Map<String,Object> metadata){for(var m:ordered(game))m.fact(game,player,event,Collections.unmodifiableMap(metadata));}
}
