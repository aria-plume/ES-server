package com.ariaplume.es.game.engine.theft;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.action.EngineItemActions;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.pending.PendingQueue;
import com.ariaplume.es.game.engine.pending.PendingContext;
import com.ariaplume.es.game.engine.review.steal.StealReviewService;
import com.ariaplume.es.game.engine.skill.PartnerSkillHandler;
import com.ariaplume.es.game.engine.turn.EnginePhases;
import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 免罚资格和实际处罚分离；固定期限持久化于原待办/协调结果，不受掉线宽限提前处理。
@Service
public class EngineTheftPenalty {
    private final EngineStore store;private final EngineFacts facts;
    @org.springframework.beans.factory.annotation.Autowired private StealReviewService review;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private PartnerSkillHandler skills;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private PendingQueue rewards;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineTheft theft;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineItemActions items;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EnginePhases phases;
    public EngineTheftPenalty(EngineStore store,EngineFacts facts){this.store=store;this.facts=facts;}
    public List<Map<String,Object>> sources(long game,long player){
        var result=new ArrayList<Map<String,Object>>();
        for(var i:store.rows("SELECT i.* FROM player_item i JOIN game_item_card c ON c.id=i.item_card_id AND c.game_id=i.game_id AND c.item_id=i.item_id AND c.owner_player_id=i.player_id AND c.player_item_id=i.id AND c.card_status='HAND' WHERE i.game_id=? AND i.player_id=? AND i.item_id=1021 AND i.location='HAND' ORDER BY i.id",game,player)) {
            EngineTheftItemRules.verify(store.admitted(game,ResourceKind.ITEM,1021));
            result.add(Map.of("cardId",n(i,"id"),"sourceType","ITEM","effectId",EngineTheftItemRules.EFFECTS.get(1021L),"playerItemId",n(i,"id"),"gameItemCardId",n(i,"item_card_id"),"itemId",1021L));
        }
        return result;
    }
    public long begin(long game,long player,long id,Map<String,Object> result,StealReviewService.Skills active){
        if(active.shadowLock()){
            result.put("penalty",exempt("SHADOW_LOCK"));
            return 0;
        }
        if(active.escape()>0){
            long instance=active.escape();
            result.put("escape",Map.of("status","OFFERED","playerPartnerId",instance));
            return offer(game,player,id,result,List.of(Map.of("cardId",instance,"sourceType","PARTNER",
                    "effectId",StealReviewService.ESCAPE,"playerPartnerId",instance,"attributeType","SPEED","baseDifficulty",6)));
        }
        return offer(game,player,id,result,sources(game,player));
    }
    private Map<String,Object> exempt(String reason){
        return Map.of("canExempt",true,"status","EXEMPTED","reasonCode",reason,"consumedItems",List.of(),
                "sources",List.of(),"punishment","HELD_IN_PLACE_END_TURN","endApplied",false);
    }
    private long offer(long game,long player,long id,Map<String,Object> result,List<Map<String,Object>> sources){
        var penalty=new LinkedHashMap<String,Object>();penalty.put("canExempt",!sources.isEmpty());penalty.put("sources",sources);penalty.put("status",sources.isEmpty()?"PUNISHED":"WAITING_CHOICE");penalty.put("reasonCode",sources.isEmpty()?"NO_PENALTY_EXEMPTION":"EXEMPTION_CHOICE_REQUIRED");penalty.put("punishment","HELD_IN_PLACE_END_TURN");penalty.put("consumedItems",List.of());penalty.put("endApplied",false);
        long reward=0;
        if(!sources.isEmpty()){
            String deadline=LocalDateTime.now().plusSeconds(30).toString();penalty.put("expiresAt",deadline);
            var candidates=sources.stream().map(s->{var copy=new LinkedHashMap<>(s);copy.put("expiresAt",deadline);return (Map<String,Object>)copy;}).toList();
            reward=rewards.enqueue(game,player,"THEFT_PENALTY","THEFT_PENALTY",id,candidates);penalty.put("rewardId",reward);
        }
        result.put("penalty",penalty);return reward;
    }
    public boolean waiting(Map<String,Object> t){
        if(t==null || t.get("result_json")==null)return false;
        Object value=object(t.get("result_json")).get("penalty");
        return value instanceof Map<?,?> && "WAITING_CHOICE".equals(s(object(value),"status"));
    }
    public String candidateReason(long game,long player,Map<String,Object> candidate){
        if(!LocalDateTime.parse(s(candidate,"expiresAt")).isAfter(LocalDateTime.now()))return "THEFT_PENALTY_DEADLINE_EXPIRED";
        if(StealReviewService.ESCAPE.equals(s(candidate,"effectId"))){
            long instance=n(candidate,"playerPartnerId");
            return instance>0 && instance==n(candidate,"cardId") && review.skills(game,player).escape()==instance?null:"TRIXIE_NOT_AVAILABLE";
        }
        return sources(game,player).stream().anyMatch(s->n(s,"cardId")==n(candidate,"cardId") && n(s,"gameItemCardId")==n(candidate,"gameItemCardId"))?null:"MASK_NOT_AVAILABLE";
    }
    public void resolve(long game,long player,Map<String,Object> head,Map<String,Object> card,boolean decline,boolean timeout){
        var t=theft.row(game,n(head,"source_id"));var result=new LinkedHashMap<>(object(t.get("result_json")));var penalty=new LinkedHashMap<>(object(result.get("penalty")));
        if(!waiting(t) || n(t,"attacker_player_id")!=player || n(penalty,"rewardId")!=n(head,"id"))throw new BusinessException(ErrorCode.GAME_REWARD_NOT_HEAD);
        boolean expired=!LocalDateTime.parse(s(penalty,"expiresAt")).isAfter(LocalDateTime.now());
        if(timeout && !expired)return;
        boolean use=!decline && !expired;
        if(result.get("escape") instanceof Map<?,?> && "OFFERED".equals(s(object(result.get("escape")),"status"))){
            long instance=n(object(result.get("escape")),"playerPartnerId"),id=n(t,"id"),reward=n(head,"id");
            if(use && (n(card,"playerPartnerId")!=instance || candidateReason(game,player,card)!=null))
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"遁走来源已失效");
            PendingContext.finish(game,reward,use?"CLAIMED":"ABANDONED",false,null);
            PendingContext.afterClose(()->{
                if(use)startEscape(game,player,instance,id,reward,result);
                else afterEscape(game,player,id,result,Map.of("playerPartnerId",instance,"status",expired?"TIMEOUT":"DECLINED"),false);
            });
            return;
        }
        if(use){
            String reason=candidateReason(game,player,card);if(reason!=null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,reason);
            var owned=store.one("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND id=? AND item_id=1021 AND location='HAND'",game,player,n(card,"playerItemId"));
            items.change(game,player,owned,"DISCARD","ITEM_DISCARDED");
            penalty.put("consumedItems",List.of(Map.of("playerItemId",n(owned,"id"),"itemId",1021L,"gameItemCardId",n(owned,"item_card_id"))));
        }
        penalty.put("status",use?"EXEMPTED":"PUNISHED");penalty.put("reasonCode",use?"MASK_USED":expired?"EXEMPTION_TIMEOUT":"EXEMPTION_DECLINED");penalty.put("resolvedAt",LocalDateTime.now().toString());result.put("penalty",penalty);
        com.ariaplume.es.game.engine.pending.PendingContext.finish(game,n(head,"id"),use?"CLAIMED":"ABANDONED",false,null);
        store.changed("UPDATE game_theft SET status='FAILED',result_json=? WHERE game_id=? AND id=? AND status='REWARD_PENDING'",json(result),game,n(t,"id"));
        com.ariaplume.es.game.engine.pending.PendingContext.afterClose(()->finish(game,n(t,"id")));
        com.ariaplume.es.history.service.GameOperationEventScope.current().recordPlayerMessage(use?"已消耗一张面具，免除偷窃处罚，可继续本回合。":expired?"免罚选择已超时，未消耗面具；已在原地受罚，进入正常回合结束流程。":"已放弃免罚，未消耗面具；已在原地受罚，进入正常回合结束流程。");
    }
    // 已认领且尚未创建判定的窗口仅存在于本次队首事务内，外部 USE_PARTNER_SKILL 不可重开。
    public boolean authorizedEscape(long game,long player,long instance,long id,long reward){
        var t=theft.active(game);
        if(t==null || n(t,"id")!=id || n(t,"attacker_player_id")!=player || !waiting(t) || n(t,"selection_reward_id")!=reward)return false;
        var result=object(t.get("result_json"));
        if(!(result.get("escape") instanceof Map<?,?>))return false;
        var escape=object(result.get("escape"));
        return "OFFERED".equals(s(escape,"status")) && n(escape,"playerPartnerId")==instance
                && store.optional("SELECT id FROM game_pending_reward WHERE game_id=? AND player_id=? AND id=? AND source_id=? AND kind='THEFT_PENALTY' AND status='CLAIMED'",game,player,reward,id)!=null;
    }
    private void startEscape(long game,long player,long instance,long id,long reward,Map<String,Object> result){
        var receipt=skills.active(game,player,Map.of("playerPartnerId",instance,"skillEffectId",StealReviewService.ESCAPE,
                "parameters",Map.of("theftId",id,"rewardId",reward)));
        var check=(PendingCheckVO)receipt.get("pendingCheck");
        result.put("escape",Map.of("status","CHECKING","playerPartnerId",instance,"checkId",check.getCheckId(),"rewardId",reward));
        result.put("penalty",Map.of("status","ESCAPE_CHECK","reasonCode","TRIXIE_CHECK_PENDING","endApplied",false,"consumedItems",List.of()));
        store.changed("UPDATE game_theft SET result_json=? WHERE game_id=? AND id=? AND status='REWARD_PENDING' AND selection_reward_id=?",json(result),game,id,reward);
        theft.publish(game,id,player,"THEFT_ESCAPE_PREPARED");
        GameOperationEventScope.current().recordPlayerMessage("已发动遁走，请确认速度判定。");
    }
    public Map<String,Object> escapeResolved(long game,long player,long instance,long id,long check,CheckLogVO roll){
        var t=theft.row(game,id);
        var result=object(t.get("result_json"));
        var escape=object(result.get("escape"));
        if(!"REWARD_PENDING".equals(s(t,"status")) || n(t,"attacker_player_id")!=player || !"CHECKING".equals(s(escape,"status"))
                || n(escape,"playerPartnerId")!=instance || n(escape,"checkId")!=check || !"SPEED".equals(roll.getAttributeType()))
            throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        boolean won=Boolean.TRUE.equals(roll.getSuccess());
        escape.put("status",won?"SUCCESS":"FAILURE");
        escape.put("finalValue",roll.getFinalValue());
        escape.put("difficulty",roll.getDifficulty());
        afterEscape(game,player,id,result,escape,won);
        return Map.of("theftId",id,"escape",escape,"penaltyStatus",s(object(result.get("penalty")),"status"));
    }
    public void cancelEscape(PendingGameCheck check){
        if(!"PARTNER_SKILL".equals(check.getBusinessType()))return;
        long game=check.getGameId(),player=check.getPlayerId();
        var t=theft.active(game);
        if(t==null || n(t,"attacker_player_id")!=player || !"REWARD_PENDING".equals(s(t,"status")))return;
        var result=object(t.get("result_json"));
        if(!(result.get("escape") instanceof Map<?,?>))return;
        var escape=object(result.get("escape"));
        if(!"CHECKING".equals(s(escape,"status")) || n(escape,"checkId")!=check.getId())return;
        escape.put("status","CANCELLED");
        store.jdbc().update("UPDATE game_runtime_effect SET status='CANCELLED' WHERE game_id=? AND player_id=? AND id=? AND source_code='PARTNER_ACTIVE_CHECK' AND status='ACTIVE'",
                game,player,check.getBusinessSourceId());
        if(!"RUNNING".equals(s(store.one("SELECT status FROM game_session WHERE id=?",game),"status"))){
            result.put("penalty",Map.of("status","CANCELLED","reasonCode","GAME_ENDED","endApplied",false,"consumedItems",List.of()));
            store.changed("UPDATE game_theft SET result_json=? WHERE game_id=? AND id=? AND status='REWARD_PENDING'",json(result),game,n(t,"id"));
            return;
        }
        afterEscape(game,player,n(t,"id"),result,escape,false);
    }
    private void afterEscape(long game,long player,long id,Map<String,Object> result,Map<String,Object> escape,boolean won){
        result.put("escape",escape);
        long reward=0;
        if(won)result.put("penalty",exempt("TRIXIE_ESCAPE"));
        else reward=offer(game,player,id,result,sources(game,player));
        store.changed("UPDATE game_theft SET status=?,selection_reward_id=?,result_json=? WHERE game_id=? AND id=? AND status='REWARD_PENDING'",
                reward>0?"REWARD_PENDING":"FAILED",reward>0?reward:null,json(result),game,id);
        if(reward>0)theft.publish(game,id,player,"THEFT_MASK_OFFERED");
        else finish(game,id);
        GameOperationEventScope.current().recordPlayerMessage(won?"遁走成功，免除偷窃处罚。":reward>0?"遁走未免罚，可选择消耗面具。":"未免除偷窃处罚，结束本回合。");
    }
    public void finish(long game,long id){
        var t=theft.row(game,id);var result=new LinkedHashMap<>(object(t.get("result_json")));var penalty=new LinkedHashMap<>(object(result.get("penalty")));
        if("WAITING_CHOICE".equals(s(penalty,"status")) || Boolean.TRUE.equals(penalty.get("outcomeRecorded")))return;
        boolean punished="PUNISHED".equals(s(penalty,"status"));penalty.put("endApplied",punished);penalty.put("outcomeRecorded",true);result.put("penalty",penalty);
        store.changed("UPDATE game_theft SET result_json=? WHERE game_id=? AND id=? AND status='FAILED'",json(result),game,id);
        long actor=n(t,"attacker_player_id");facts.event(game,actor,"THEFT_PENALTY_RESOLVED","THEFT",id,"PLAYER",actor,s(penalty,"status"),null,null,penalty);
        theft.publish(game,id,actor,"THEFT_PENALTY_RESOLVED");
        if(punished)phases.end(game);
    }
}
