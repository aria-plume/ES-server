package com.ariaplume.es.game.engine.review.expansion;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.history.service.GameOperationEventScope;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 未审核：分组只提交服务端事实，任务锁定、奖励调整和主动兑现仍归原任务引擎。
@Service
public class QuestPackSupport {
    private final EngineStore store;private final EngineFacts facts;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.attribute.EngineAttributes attributes;
    public QuestPackSupport(EngineStore store,@org.springframework.context.annotation.Lazy EngineFacts facts){this.store=store;this.facts=facts;}
    public void advance(long game,long player,long playerQuestId,int units,Map<String,Object> details){
        var scope=GameOperationEventScope.current();
        if(!org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive() || scope==null || !scope.matches(game,scope.operationId()))throw new IllegalStateException("未审核任务推进必须在原对局事务内");
        if(units<=0)throw new BusinessException(ErrorCode.PARAM_INVALID,"任务推进必须是正整数");
        var session=store.one("SELECT status FROM game_session WHERE id=? FOR UPDATE",game);
        if(!"RUNNING".equals(s(session,"status")))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"对局已结束");
        var q=store.optional("SELECT * FROM player_quest WHERE game_id=? AND player_id=? AND id=? AND status='IN_PROGRESS' FOR UPDATE",game,player,playerQuestId);
        if(q==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"任务实例不属于当前玩家或不在进行中");
        var config=store.admitted(game,ResourceKind.QUEST,n(q,"quest_id"));
        if(!QuestPackRules.supports(s(config,"quest_code")) || QuestPackRules.continuous(config))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"不是可推进的本批任务");
        var proof=new LinkedHashMap<String,Object>(Objects.requireNonNull(details));
        if("OFFICIAL_QUEST_030".equals(s(config,"quest_code"))){int mind=attributes.calculate(game,player).lowestMind();if(!(proof.get("lowestMind") instanceof Number) || n(proof,"lowestMind")!=mind || n(proof,"targetSteps")!=(mind<2?8:12))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"长跑进度缺少本次实际心灵及步数阈值");}
        if(Boolean.TRUE.equals(proof.get("forceComplete")) && (!"OFFICIAL_QUEST_030".equals(s(config,"quest_code")) || n(proof,"targetSteps")!=8 || attributes.calculate(game,player).lowestMind()>=2 || n(q,"progress")+(long)units<8))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"提前达标缺少本次低心灵八步证据");
        for(String key:List.of("baseCoins","basePrestige","baseItems"))if(proof.containsKey(key)){
            var value=proof.get(key);if(!(value instanceof Integer || value instanceof Long) || ((Number)value).longValue()<0 || ((Number)value).longValue()>Integer.MAX_VALUE)throw new BusinessException(ErrorCode.PARAM_INVALID,"任务基础奖励覆盖值无效");
        }
        proof.put("source","QUEST_PACK");proof.put("reviewStatus","UNREVIEWED_LOCAL");proof.put("questId",n(q,"quest_id"));proof.put("playerQuestId",playerQuestId);proof.put("questCode",s(config,"quest_code"));proof.put("units",units);proof.put("sourceOperationId",scope.operationId());
        facts.event(game,player,QuestPackRules.EVENT,"PLAYER_QUEST",playerQuestId,"QUEST",n(q,"quest_id"),"SUCCESS","QUEST_PROGRESS",units,proof);
    }
}
