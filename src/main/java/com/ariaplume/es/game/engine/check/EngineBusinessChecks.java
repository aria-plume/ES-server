package com.ariaplume.es.game.engine.check;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.pending.PendingQueue;
import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.work.vo.WorkResultVO;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 非任务判定的权威业务结算；仅由正式待判定最终确认调用，共享原收入及抽牌规则。
@Service
public class EngineBusinessChecks {
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.skill.PartnerPresentations partnerPresentations;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.skill.SkillDispatcher skills;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.reward.RewardSettlementService rewardSettlement;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.EnginePartnerToken token;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    private final EngineStore store;private final EngineFacts facts;private final EngineQuests quests;
    private final EngineDecks decks;private final PendingQueue rewards;
    public EngineBusinessChecks(EngineStore store,EngineFacts facts,EngineQuests quests,EngineDecks decks,PendingQueue rewards){this.store=store;this.facts=facts;this.quests=quests;this.decks=decks;this.rewards=rewards;}
    public Map<String,Object> workRule(long game,long player,String attribute) {
        var p=store.player(game,player);var cell=store.config(game,ResourceKind.CELL,n(p,"current_cell_id"));
        var rule=store.configs(game,ResourceKind.WORK,true).stream().filter(w->n(w,"cell_id")==n(p,"current_cell_id") || tag(cell,s(w,"required_cell_tag")))
                .sorted(Comparator.comparingLong(w->n(w,"id"))).findFirst().orElseThrow(()->new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"当前位置不是打工点"));
        if(attribute==null || !com.ariaplume.es.game.engine.attribute.AttributeCalculator.KEYS.contains(attribute.toLowerCase(Locale.ROOT))
                || (!"ANY".equals(s(rule,"attribute_type")) && !Objects.equals(attribute,s(rule,"attribute_type"))))throw new BusinessException(ErrorCode.PARAM_INVALID,"该打工点的判定属性不匹配");
        return rule;
    }
    public WorkResultVO settleWork(long game,long player,Map<String,Object> rule,CheckLogVO check,Long pendingId) {
        int coins=check.getSuccess()?(int)n(rule,"reward_coins"):0;
        var data=new LinkedHashMap<String,Object>();data.put("workId",n(rule,"id"));data.put("checkId",pendingId);data.put("attributeType",check.getAttributeType());data.put("finalValue",check.getFinalValue());data.put("rewardCoins",coins);
        data.put("success",check.getSuccess());data.put("cellId",n(store.player(game,player),"current_cell_id"));
        var plan=rewardSettlement.prepare(game,player,"WORK_REWARD",Map.of("COINS",coins),data);data.put("originalRewardCoins",coins);coins=plan.adjusted().getOrDefault("COINS",0);data.put("rewardCoins",coins);data.put("rewardPlan",plan);rewardSettlement.pay(game,player,"WORK_REWARD",plan,data);
        partnerPresentations.rewards(game,player,partnerPresentations.rewards(plan),Map.of("checkId",pendingId));
        facts.event(game,player,"WORK_RESOLVED","WORK",n(rule,"id"),"WORK",n(rule,"id"),check.getSuccess()?"SUCCESS":"FAILURE","WORK_RESULT",null,data);
        return new WorkResultVO((int)n(rule,"social_cost"),(int)n(store.player(game,player),"current_social_points"),coins,(int)n(store.player(game,player),"coins"),check,false);
    }
    public Long revealPartners(long game,long player,CheckLogVO check) {
        int value=check.getFinalValue(),count=value<=4?1:value<=6?2:value<=8?3:4;int baseCount=count;
        var changes=skills.dispatch(com.ariaplume.es.game.engine.skill.SkillContext.of(game,player,com.ariaplume.es.game.engine.skill.SkillContext.Timing.RECRUIT_COUNT,Map.of()));
        for(var result:changes)count=Math.addExact(count,(int)n(result.values(),"count"));
        var cards=new ArrayList<>(decks.drawPartners(game,count));int ordinaryCount=cards.size();
        int extra=Math.max(0,ordinaryCount-baseCount);for(var result:changes)if("PARTNER".equals(result.sourceType()) && n(result.values(),"count")>0){int actual=Math.min(extra,(int)n(result.values(),"count"));if(actual>0)partnerPresentations.effect(game,player,result.sourceId(),result.effectId(),Map.of("baseRequestedCount",baseCount,"requestedCount",baseCount+actual,"actualCount",actual));extra-=actual;}
        cards.addAll(token.take(game,player));if(cards.isEmpty())return null;
        var session=store.one("SELECT * FROM game_session WHERE id=?",game);
        long offer=store.insert("INSERT INTO player_partner_offer(game_id,player_id,status,created_round,created_turn_seq) VALUES(?,?,'OPEN',?,?)",game,player,n(session,"current_round"),n(session,"current_turn_seq"));
        var choices=new ArrayList<Map<String,Object>>();
        for(int i=0;i<cards.size();i++) {
            var card=cards.get(i);long id=n(card,"id"),partner=n(card,"partner_id");store.admitted(game,ResourceKind.PARTNER,partner);
            decks.lifecycle().transition(game,com.ariaplume.es.game.engine.resource.DeckKind.PARTNER,id,"PENDING","OFFER",Map.of("offer_id",offer,"offer_slot_no",i+1,"owner_player_id",player));
            var candidate=new LinkedHashMap<String,Object>(Map.of("cardId",id,"partnerId",partner,"offerId",offer));
            if(card.get("tokenReservationId")!=null){candidate.put("tokenReservationId",n(card,"tokenReservationId"));candidate.put("candidateSource","TOKEN_RESERVED");}else candidate.put("candidateSource","NORMAL_DRAW");choices.add(candidate);
            facts.event(game,player,"PARTNER_OFFER_REVEALED","PARTNER_CARD",id,"PARTNER",partner,"SUCCESS","CARD_STATUS",null,Map.of("offerId",offer,"fromStatus",card.get("tokenReservationId")==null?"DECK":"RESERVED","toStatus","OFFER"));
        }
        rewards.enqueue(game,player,"PARTNER","PARTNER_RECRUIT",offer,choices);return offer;
    }
}
