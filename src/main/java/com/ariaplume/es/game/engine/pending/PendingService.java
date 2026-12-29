package com.ariaplume.es.game.engine.pending;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;

import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
@Service
public class PendingService {
    @org.springframework.beans.factory.annotation.Autowired private PendingRepository rows;
    @org.springframework.beans.factory.annotation.Autowired private PendingDispatcher dispatcher;
    private final PendingQueue queue;private final PendingBusinessHandlers handlers;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.EnginePartnerToken token;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.theft.EngineTheft theft;
    public PendingService(PendingQueue q,PendingBusinessHandlers h){queue=q;handlers=h;}
    public Map<String,Object> head(long game){return queue.head(game);}
    public long enqueue(long g,long p,String k,String s,Long id,List<Map<String,Object>> c){return queue.enqueue(g,p,k,s,id,c);}
    public boolean canAbandon(String kind){return PendingPolicy.canAbandon(kind);}
    private void apply(PendingContext c){if(c.result!=null){var r=c.result;if(r.status()!=null)rows.finish(c.game,c.id,r.status(),r.updateReason(),r.reason());else if(r.candidates()!=null)rows.refresh(c.game,c.id,r.candidates(),r.updateReason(),r.reason());}for(var action:c.after)action.run();}
    public PendingHandling resolve(long game,long player,Map<String,Object> payload){var head=head(game);if(head==null || n(head,"player_id")!=player || PendingParameters.number(payload,"rewardId")!=n(head,"id"))throw new BusinessException(ErrorCode.GAME_REWARD_NOT_HEAD);boolean abandon=Boolean.TRUE.equals(payload.get("abandon"));if(abandon && !canAbandon(s(head,"kind")))throw new BusinessException(ErrorCode.GAME_REWARD_ABANDON_FORBIDDEN);boolean recruit="PARTNER_RECRUIT".equals(s(head,"source_type"));if((payload.containsKey("playerItemId") || payload.containsKey("playerItemIds") || payload.containsKey("prestigeToCoins")) && (!recruit || abandon))throw new BusinessException(ErrorCode.PARAM_INVALID,"只有道具支付招募可提交物品实例");long chosen=abandon?-1:recruit?PendingParameters.positive(payload,"cardId"):PendingParameters.number(payload,"cardId");var cards=objects(head.get("candidates_json"));var card=cards.stream().filter(c->n(c,"cardId")==chosen).findFirst().orElse(null);if(!abandon && card==null)throw new BusinessException(ErrorCode.PARAM_INVALID,"选择不属于队首候选");try(var context=new PendingContext(game,n(head,"id"))){var result=dispatcher.handler(head).handle(new PendingRequest(game,player,head,payload,cards,card,abandon));context.result=result.transition();context.after.clear();context.after.addAll(result.afterClose());apply(context);return result;}}
    public void refresh(long game){var head=head(game);if(head==null)return;try(var context=new PendingContext(game,n(head,"id"))){if("FORCED_ORGANIZE".equals(s(head,"kind")))handlers.refreshOrganization(game);else if("TRAILER_START".equals(s(head,"kind")))handlers.refreshItemChoices(game);apply(context);}}
    public String candidateExecutionReason(long g,Map<String,Object> h,Map<String,Object> c){return handlers.candidateExecutionReason(g,h,c);}
    public String candidateCapacityReason(long g,Map<String,Object> h,Map<String,Object> c){return handlers.candidateCapacityReason(g,h,c);}
    public void resolveOfflineHead(long game,long player){
        var head=head(game);if(head==null || n(head,"player_id")!=player)throw new BusinessException(ErrorCode.GAME_REWARD_NOT_HEAD);long original=n(head,"id");String kind=s(head,"kind");
        if("TOKEN_CHOICE".equals(kind)){if(token.due(head))resolve(game,player,Map.of("rewardId",original,"abandon",true));return;}
        if("THEFT_PENALTY".equals(kind)){var t=theft.row(game,n(head,"source_id"));var data=object(object(t.get("result_json")).get("penalty"));if(!java.time.LocalDateTime.parse(s(data,"expiresAt")).isAfter(java.time.LocalDateTime.now()))resolve(game,player,Map.of("rewardId",original,"abandon",true));return;}
        if("FORCED_ORGANIZE".equals(kind)){refresh(game);head=head(game);if(head==null || n(head,"id")!=original || n(head,"player_id")!=player)return;}
        if(Set.of("CHARACTER_START","FORCED_ORGANIZE","FORCED_TARGET").contains(kind)){
            var candidates="FORCED_TARGET".equals(kind)?handlers.legalTargets(game,head):"FORCED_ORGANIZE".equals(kind)?handlers.organizeTargets(game,player):objects(head.get("candidates_json"));
            if(candidates.isEmpty()){if(!"FORCED_TARGET".equals(kind))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"强制角色待办没有合法选项");try(var c=new PendingContext(game,original)){handlers.skip(game,player,head);apply(c);}return;}
            var choice=candidates.get(new java.security.SecureRandom().nextInt(candidates.size()));resolve(game,player,Map.of("rewardId",original,"cardId",n(choice,"cardId")));return;
        }
        resolve(game,player,Map.of("rewardId",original,"abandon",true));
    }
}
