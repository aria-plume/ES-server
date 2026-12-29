package com.ariaplume.es.game.engine.review.contracts;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.review.ReviewModule;
import com.ariaplume.es.game.engine.review.expansion.QuestPackSupport;
import com.ariaplume.es.history.service.GameOperationEventScope;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 本地未审核。修正只投影当前实卡，进度交由原操作事务中的任务事实链消费。
@Service
public class ContractQuests implements ReviewModule {
    private static final String WINTER="OFFICIAL_QUEST_005", THEFT="OFFICIAL_QUEST_008",
            TRAINING="OFFICIAL_QUEST_024", VEGAS="OFFICIAL_QUEST_028",
            MANEHATTAN="OFFICIAL_QUEST_029", ANGER="OFFICIAL_QUEST_063";
    private static final String STATUS="UNREVIEWED_LOCAL";
    private final EngineStore store;
    private final QuestPackSupport pack;

    public ContractQuests(EngineStore store,@Lazy QuestPackSupport pack){
        this.store=store;
        this.pack=pack;
    }
    @Override public String key(){return "contracts";}

    // 此查询也从属性计算进入，不能回调任务展示、技能或队伍计算。
    private List<Map<String,Object>> held(long game,long player){
        return store.rows("""
                SELECT p.id,p.quest_id,q.logical_code AS quest_code
                FROM player_quest p
                JOIN game_copy_quest q ON q.game_id=p.game_id AND q.source_id=p.quest_id AND q.admitted=1
                JOIN game_quest_deck d ON d.game_id=p.game_id AND d.player_quest_id=p.id
                  AND d.quest_id=p.quest_id AND d.owner_player_id=p.player_id AND d.status='HELD'
                WHERE p.game_id=? AND p.player_id=? AND p.status='IN_PROGRESS'
                ORDER BY p.id
                """,game,player);
    }
    private record Modifiers(int mind,int difficulty){}
    private Modifiers modifiers(long game,long player){
        int mind=0,difficulty=0;
        for(var q:held(game,player)){
            switch(s(q,"quest_code")){
                case WINTER -> difficulty++;
                case THEFT,TRAINING -> mind--;
                case ANGER -> {mind-=2;difficulty++;}
            }
        }
        return new Modifiers(mind,difficulty);
    }
    public int difficultyDelta(long game,long player){return modifiers(game,player).difficulty();}
    public int mindDelta(long game,long player){return modifiers(game,player).mind();}
    @Override public Map<String,Object> view(long game,long player){
        var value=modifiers(game,player);
        return Map.of("reviewStatus",STATUS,"mindDelta",value.mind(),"difficultyDelta",value.difficulty());
    }

    public void validatePayment(long game,long player,Map<String,Object> instance,Map<String,Object> config){
        String code=s(config,"quest_code");
        if(VEGAS.equals(code) || MANEHATTAN.equals(code))
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"该任务必须在指定交换处完成实际兑换");
        if(!TRAINING.equals(code))return;
        if(!"PAY_RESOURCE".equals(s(config,"trigger_type")) || !"SHOP".equals(s(config,"required_cell_tag"))
                || n(config,"required_coin_cost")!=2 || n(config,"required_social_cost")!=0 || n(config,"required_prestige_cost")!=0
                || held(game,player).stream().noneMatch(q->n(q,"id")==n(instance,"id") && TRAINING.equals(s(q,"quest_code"))))
            throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"铁威训练营实卡或支付条件不一致");
    }

    @Override public void fact(long game,long player,String event,Map<String,Object> data){
        String code=switch(event){
            case "CHECK_RESOLVED" -> WINTER;
            case "THEFT_STARTED" -> THEFT;
            case "COINS_SPENT" -> "QUEST_PAYMENT".equals(s(data,"source")) && TRAINING.equals(s(data,"questCode"))?TRAINING:null;
            case "RESOURCE_EXCHANGED" -> exchange(data);
            case "ARRIVE_CELL" -> ANGER;
            default -> null;
        };
        if(code==null)return;
        var scope=GameOperationEventScope.current();
        if(scope==null || !scope.matches(game,scope.operationId()) || !TransactionSynchronizationManager.isActualTransactionActive())return;
        for(var q:held(game,player)){
            long instance=n(q,"id");
            if(!code.equals(s(q,"quest_code")) || scope.excludesQuest(instance))continue;
            switch(code){
                case WINTER -> countCheck(game,player,instance,data,scope.operationId());
                case THEFT -> theftStarted(game,player,instance,data);
                case TRAINING -> {
                    if(!"PAY_QUEST_RESOURCE".equals(scope.actionType()) || n(data,"playerQuestId")!=instance || n(data,"questId")!=n(q,"quest_id")
                            || n(data,"beforeValue")-n(data,"afterValue")!=2 || !at(game,player,data,"SHOP")
                            || n(store.player(game,player),"coins")!=n(data,"afterValue"))
                        throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"铁威训练营缺少本次实付凭据");
                    pack.advance(game,player,instance,1,Map.of("coinsPaid",2));
                }
                case VEGAS,MANEHATTAN -> {
                    if(!"RESOURCE_EXCHANGE".equals(scope.actionType()) || !at(game,player,data,"EXCHANGE",
                            VEGAS.equals(code)?"LAS_PEGASUS":"HIGH_CLASS_PLACE"))continue;
                    pack.advance(game,player,instance,1,Map.of("direction",s(data,"direction"),"groups",n(data,"groups"),
                            "coinsChange",n(data,"coinsChange"),"prestigeChange",n(data,"prestigeChange"),
                            "baseCoins",0,"basePrestige",2,"baseItems",1));
                }
                case ANGER -> arrived(game,player,instance,data,scope.operationId());
            }
        }
    }

    private static String exchange(Map<String,Object> data){
        long groups=n(data,"groups"),coins=n(data,"coinsChange"),prestige=n(data,"prestigeChange");
        if(groups<=0 || !"SUCCESS".equals(s(data,"resultType")))return null;
        // 只校验实际收支方向与声望组数；金币价格由原兑换报价决定，含 070 的折扣。
        if("PRESTIGE_TO_COINS".equals(s(data,"direction")) && coins>0 && prestige==-groups)return VEGAS;
        if("COINS_TO_PRESTIGE".equals(s(data,"direction")) && coins<0 && prestige==groups)return MANEHATTAN;
        return null;
    }
    private boolean at(long game,long player,Map<String,Object> data,String... tags){
        long cell=n(data,"cellId");
        if(cell<=0 || n(store.player(game,player),"current_cell_id")!=cell)return false;
        var actual=store.config(game,ResourceKind.CELL,cell);
        for(String tag:tags)if(!tag(actual,tag))return false;
        return true;
    }
    private void arrived(long game,long player,long instance,Map<String,Object> data,String operation){
        long target=n(data,"targetCellId"),from=n(data,"fromCellId"),position=n(data,"positionExecutionId");
        if(target!=n(data,"cellId") || from<=0 || from==target || position<=0 || !at(game,player,data,"TWILIGHT_CASTLE"))return;
        var row=store.optional("""
                SELECT result_json FROM game_phase_execution WHERE game_id=? AND player_id=? AND id=?
                AND phase='EVENT' AND effect_code LIKE 'POSITION:%' AND status='DONE'
                """,game,player,position);
        if(row==null)return;
        var proof=object(row.get("result_json"));
        if(operation.equals(s(proof,"operationId")) && n(proof,"targetCellId")==target && n(proof,"fromCellId")==from)
            pack.advance(game,player,instance,1,Map.of("positionExecutionId",position,"targetCellId",target));
    }
    private void theftStarted(long game,long player,long instance,Map<String,Object> data){
        long id=n(data,"theftId");
        if(id<=0)return;
        var attempt=store.optional("""
                SELECT t.id FROM game_theft t JOIN pending_game_check c
                ON c.id=t.attacker_check_id AND c.game_id=t.game_id AND c.player_id=t.attacker_player_id
                  AND c.business_type='THEFT' AND c.business_source_id=t.id AND c.status='WAITING_ROLL'
                WHERE t.game_id=? AND t.attacker_player_id=? AND t.id=? AND t.status='CHECKING'
                """,game,player,id);
        if(attempt!=null)pack.advance(game,player,instance,1,Map.of("theftId",id));
    }
    private void countCheck(long game,long player,long instance,Map<String,Object> data,String operation){
        long check=n(data,"checkId"),log=n(data,"checkLogId");
        if(check<=0 || log<=0)return;
        var row=store.optional("""
                SELECT c.effective_dice FROM pending_game_check c JOIN game_check_log l
                ON l.game_id=c.game_id AND l.player_id=c.player_id AND l.id=?
                  AND l.dice=c.effective_dice AND l.final_value=c.final_value
                WHERE c.game_id=? AND c.player_id=? AND c.id=? AND c.status='COMPLETED'
                  AND c.settlement_operation_id=? AND c.authorization_round=? AND c.business_type<>'FOREST_MOVE'
                """,log,game,player,check,operation,n(data,"authorizationRound"));
        if(row==null)return;
        long dice=n(row,"effective_dice");
        if(dice<1 || dice>6 || dice!=n(data,"effectiveDice"))return;
        // 原对局锁内按判定去重；若推进或后续结算失败，凭据与事实一起回滚。
        String key="CONTRACT_CHECK:"+check;
        if(store.optional("SELECT id FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=0 AND phase='EVENT' AND effect_code=?",
                game,player,key)!=null)return;
        var proof=Map.<String,Object>of("checkId",check,"checkLogId",log,"effectiveDice",dice,"playerQuestId",instance,"reviewStatus",STATUS);
        store.insert("INSERT INTO game_phase_execution(game_id,player_id,personal_turn_no,phase,effect_code,priority,status,result_json) VALUES(?,?,0,'EVENT',?,0,'DONE',?)",
                game,player,key,json(proof));
        pack.advance(game,player,instance,(int)dice,proof);
    }
}
