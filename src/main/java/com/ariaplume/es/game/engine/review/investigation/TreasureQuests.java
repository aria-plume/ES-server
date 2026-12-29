package com.ariaplume.es.game.engine.review.investigation;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.pending.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.review.ReviewModule;
import com.ariaplume.es.game.engine.review.expansion.QuestPackSupport;
import com.ariaplume.es.history.service.GameOperationEventScope;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// UNREVIEWED_LOCAL：宝藏目标只提供权威增量，普通锁定/提交/发奖仍归原任务引擎。
@Service
public class TreasureQuests implements ReviewModule {
    public static final String AMBASSADOR="OFFICIAL_QUEST_069", MONEY="OFFICIAL_QUEST_070", HERO="OFFICIAL_QUEST_072", CONTINUOUS="OFFICIAL_QUEST_074";
    public static final Set<String> CODES=Set.of(AMBASSADOR,MONEY,HERO,CONTINUOUS);
    private static final String SOURCE="TREASURE_CONTINUE", ONCE="TREASURE_PACK_ONCE", DISCOUNT="TREASURE_EXCHANGE";
    private final EngineStore store;private final EngineFacts facts;private final EngineDecks decks;private final PendingQueue queue;private final QuestPackSupport progress;
    public TreasureQuests(EngineStore store,@Lazy EngineFacts facts,@Lazy EngineDecks decks,@Lazy PendingQueue queue,@Lazy QuestPackSupport progress){this.store=store;this.facts=facts;this.decks=decks;this.queue=queue;this.progress=progress;}
    public String key(){return "treasureQuests";}
    public static boolean supports(Map<String,Object> q){return CODES.contains(s(q,"quest_code"));}
    public static void validate(Map<String,Object> q){String code=s(q,"quest_code");if(!supports(q) || !"TREASURE".equals(s(q,"quest_pool_type")) || n(q,"enabled")!=1)throw new BusinessException(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,"宝藏任务来源不匹配");if(CONTINUOUS.equals(code) && (!"FULL_SOCIAL_CHECK".equals(s(q,"trigger_type")) || !"CRYSTAL_CASTLE".equals(s(q,"required_cell_tag")) || n(q,"difficulty_level")!=9 || n(q,"require_full_social")!=1 || !Set.of("CHARM","MIND").equals(new HashSet<>(Arrays.asList(Objects.toString(q.get("check_attribute_types"),"").split(","))))))throw new BusinessException(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,"074持续规则副本不匹配");}
    private List<Map<String,Object>> held(long game,long player){return store.rows("SELECT p.*,q.logical_code AS quest_code FROM player_quest p JOIN game_copy_quest q ON q.game_id=p.game_id AND q.source_id=p.quest_id AND q.admitted=1 WHERE p.game_id=? AND p.player_id=? AND p.status IN('IN_PROGRESS','READY_TO_SUBMIT') ORDER BY p.id",game,player);}
    private Map<String,Object> active(long game,long player,String code){return held(game,player).stream().filter(q->code.equals(s(q,"quest_code")) && "IN_PROGRESS".equals(s(q,"status"))).findFirst().orElse(null);}
    public boolean preventInvestigationTreasure(long game,long player){return active(game,player,AMBASSADOR)!=null;}
    public boolean suppress(long game,long player,long questId){return active(game,player,HERO)!=null && "PUBLIC".equals(s(store.admitted(game,ResourceKind.QUEST,questId),"quest_pool_type"));}
    public int exchangeCoinsCost(long game,long player){return store.rows("SELECT id FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code=? AND status='ACTIVE'",game,player,DISCOUNT).isEmpty()?3:2;}
    private boolean claim(long game,long player,long instance,String kind,long source){String key="TP:"+instance+":"+kind+":"+source;if(!store.rows("SELECT id FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_key=?",game,player,key).isEmpty())return false;store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,?,?,'STATE',0,?,0,'ACTIVE')",game,player,ONCE,key,json(Map.of("reviewStatus","UNREVIEWED_LOCAL","playerQuestId",instance,"kind",kind,"sourceId",source)));return true;}
    private void add(long game,long player,Map<String,Object> q,String kind,long source,int reward){if(q==null || !claim(game,player,n(q,"id"),kind,source))return;progress.advance(game,player,n(q,"id"),1,Map.of("sourceKind",kind,"sourceId",source,"baseCoins",0,"basePrestige",reward,"baseItems",0));}
    private void money(long game,long player){var q=active(game,player,MONEY);if(q!=null && n(store.player(game,player),"coins")>=10)add(game,player,q,"MONEY_LOCK",n(q,"id"),0);}
    @Override public void start(long game,long player){money(game,player);}
    @Override public void fact(long game,long player,String event,Map<String,Object> data){if(!"RUNNING".equals(s(store.one("SELECT status FROM game_session WHERE id=?",game),"status")))return;switch(event){
        case "QUEST_ACCEPTED","COINS_GAINED","COINS_SPENT"->money(game,player);
        case "INVESTIGATION_SUCCESS"->{long check=n(data,"checkId");var actual=store.optional("SELECT id FROM pending_game_check WHERE id=? AND game_id=? AND player_id=? AND business_type='INVESTIGATION' AND status='COMPLETED' AND success=1",check,game,player);if(actual!=null)add(game,player,active(game,player,AMBASSADOR),"INVESTIGATION",check,15);}
        case "QUEST_COMPLETED"->{long id=n(data,"playerQuestId"),quest=n(data,"questId");if(id<=0 || quest<=0)return;var completed=store.optional("SELECT id FROM player_quest WHERE id=? AND game_id=? AND player_id=? AND quest_id=? AND status='COMPLETED'",id,game,player,quest);if(completed==null)return;String code=s(store.admitted(game,ResourceKind.QUEST,quest),"quest_code");if(MONEY.equals(code) && !Boolean.TRUE.equals(data.get("rewardSuppressed")) && claim(game,player,id,"EXCHANGE",id))store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,?,?,'PASSIVE',0,?,0,'ACTIVE')",game,player,DISCOUNT,"TREASURE_EXCHANGE:"+id,json(Map.of("reviewStatus","UNREVIEWED_LOCAL","playerQuestId",id,"coinCost",2)));if("PUBLIC".equals(s(store.admitted(game,ResourceKind.QUEST,quest),"quest_pool_type")))add(game,player,active(game,player,HERO),"ORDINARY_COMPLETED",id,15);}
        case "CHECK_RESOLVED"->continuous(game,player,data);
        default->{}
    }}
    private void continuous(long game,long player,Map<String,Object> data){long id=n(data,"checkId");if(id<=0)return;var c=store.optional("SELECT * FROM pending_game_check WHERE id=? AND game_id=? AND player_id=? AND business_type='QUEST' AND status='COMPLETED'",id,game,player);if(c==null || n(c,"player_quest_id")<=0)return;var q=active(game,player,CONTINUOUS);if(q==null || n(q,"id")!=n(c,"player_quest_id") || n(q,"quest_id")!=n(c,"quest_id"))return;var config=store.admitted(game,ResourceKind.QUEST,n(q,"quest_id"));validate(config);if(!Set.of("CHARM","MIND").contains(s(c,"attribute_type")) || !claim(game,player,n(q,"id"),"CONTINUOUS",id))return;
        boolean success=n(c,"success")==1;var choices=success?List.<Map<String,Object>>of(Map.of("cardId",1,"mode","REWARD","resource","PRESTIGE","amount",2,"playerQuestId",n(q,"id"),"checkId",id),Map.of("cardId",2,"mode","REWARD","resource","COINS","amount",4,"playerQuestId",n(q,"id"),"checkId",id)):List.<Map<String,Object>>of(Map.of("cardId",1,"mode","KEEP","payCoins",2,"playerQuestId",n(q,"id"),"checkId",id),Map.of("cardId",2,"mode","LEAVE","payCoins",0,"playerQuestId",n(q,"id"),"checkId",id));queue.enqueue(game,player,"OPTIONAL",SOURCE,id,choices);
    }
    public PendingHandling resolve(PendingRequest r){if(!SOURCE.equals(r.source()) || !"OPTIONAL".equals(r.kind()) || !Set.of("rewardId","cardId","abandon").containsAll(r.payload().keySet()))throw new BusinessException(ErrorCode.PARAM_INVALID,"仅接受074原队首选择");var first=r.candidates().get(0);long instance=n(first,"playerQuestId"),check=n(first,"checkId");if(n(r.head(),"source_id")!=check)throw new BusinessException(ErrorCode.GAME_REWARD_NOT_HEAD);var q=active(r.game(),r.player(),CONTINUOUS);if(q==null || n(q,"id")!=instance)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"持续任务实例已变化");var marker=store.one("SELECT id FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code=? AND source_key=? AND status='ACTIVE'",r.game(),r.player(),ONCE,"TP:"+instance+":CONTINUOUS:"+check);boolean success="REWARD".equals(s(first,"mode"));boolean kept=true;int paid=0;
        if(success){if(!r.abandon())facts.resource(r.game(),r.player(),s(r.card(),"resource"),(int)n(r.card(),"amount"),SOURCE,Map.of("playerQuestId",instance,"checkId",check));}
        else{boolean pay=!r.abandon() && "KEEP".equals(s(r.card(),"mode")) && n(store.player(r.game(),r.player()),"coins")>=2;if(pay){facts.resource(r.game(),r.player(),"COINS",-2,SOURCE,Map.of("playerQuestId",instance,"checkId",check));paid=2;}else{kept=false;long card=n(store.one("SELECT id FROM game_quest_deck WHERE game_id=? AND owner_player_id=? AND player_quest_id=? AND status='HELD'",r.game(),r.player(),instance),"id");store.changed("UPDATE player_quest SET status='FAILED' WHERE game_id=? AND player_id=? AND id=? AND status='IN_PROGRESS'",r.game(),r.player(),instance);decks.lifecycle().discard(r.game(),DeckKind.QUEST,card,"HELD",r.player(),SOURCE,Map.of("playerQuestId",instance,"checkId",check));facts.event(r.game(),r.player(),"QUEST_TERMINATED","PLAYER_QUEST",instance,"QUEST",n(q,"quest_id"),"SUCCESS",null,null,Map.of("source",SOURCE,"playerQuestId",instance,"questId",n(q,"quest_id"),"noPenalty",true));}}
        store.changed("UPDATE game_runtime_effect SET status='CONSUMED',payload_json=? WHERE id=? AND status='ACTIVE'",json(Map.of("reviewStatus","UNREVIEWED_LOCAL","playerQuestId",instance,"checkId",check,"success",success,"kept",kept,"paidCoins",paid)),n(marker,"id"));
        // 普通行动回执不透传任意业务Map，结果同步写入原操作日志供恢复展示。
        var scope=GameOperationEventScope.current();if(scope!=null)scope.recordPlayerMessage(success?(r.abandon()?"已放弃本次奖励，074持续保留。":"已领取本次奖励，074持续保留。"):kept?"已支付2金币，074持续保留。":"074已无惩罚终止，未扣续留费用。");
        return new PendingHandling(Map.of("reviewStatus","UNREVIEWED_LOCAL","playerQuestId",instance,"continued",kept,"paidCoins",paid),new PendingResult(r.abandon()?"ABANDONED":"CLAIMED",true,null,null),List.of());
    }
    public Map<String,Object> view(long game,long player){return Map.of("reviewStatus","UNREVIEWED_LOCAL","quests",held(game,player).stream().filter(q->CODES.contains(s(q,"quest_code"))).toList(),"coinsPerPrestige",exchangeCoinsCost(game,player));}
}
