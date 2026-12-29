package com.ariaplume.es.game.engine.partner;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.action.PartnerRosterService;
import com.ariaplume.es.game.engine.pending.*;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.partner.vo.PartnerRecruitPaymentVO;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
@Service
public class PartnerRecruitment {
    @org.springframework.beans.factory.annotation.Autowired private EngineStore store;
    @org.springframework.beans.factory.annotation.Autowired private PartnerRecruitmentRules rules;
    @org.springframework.beans.factory.annotation.Autowired private PartnerRosterService roster;
    @org.springframework.beans.factory.annotation.Autowired private PartnerTeam team;
    @org.springframework.beans.factory.annotation.Autowired private EngineItemState itemState;
    @org.springframework.beans.factory.annotation.Autowired private PendingQueue queue;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.check.EngineChecks checks;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private PendingService pending;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    public record Acquisition(PartnerRecruitPaymentVO payment,PendingCheckVO pendingCheck){}
    public Acquisition acquire(long game,long player,Map<String,Object> card,Map<String,Object> payload,String source){
        long partner=n(card,"partnerId");if(roster.holdsPartner(game,player,partner))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"已持有该伙伴");
        boolean recruit="PARTNER_RECRUIT".equals(source);var head=queue.head(game);
        if(recruit && !rules.currentRecruitCard(game,head,card))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"该候选实卡已不可招募");
        var attempt=recruit?attempt(game,head,card,payload):null;
        if(attempt!=null){var proof=object(attempt.get("payload_json"));if("PASSED".equals(s(proof,"state"))){
            if(rules.intercept(game,player,card,payload,payment(object(proof.get("payment"))))){proof.put("state","SETTLED");proof.put("intercepted",true);store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE id=? AND game_id=?",json(proof),n(attempt,"id"),game);return new Acquisition(null,null);}
            requireCapacity(game,player,partner,null,Set.of());
            long instance=roster.join(game,player,card,source);proof.put("playerPartnerId",instance);proof.put("state","SETTLED");store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE id=? AND game_id=?",json(proof),n(attempt,"id"),game);
            return new Acquisition(payment(object(proof.get("payment"))),null);
        }throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"该卡该方式已发动判定，失败或取消后不可再试");}
        var selectedRule=recruit?rules.ruleForPayload(game,partner,payload):Map.<String,Object>of();
        boolean extra="SOCIAL_CHECK".equals(s(selectedRule,"condition_type"));
        if(extra && payload.containsKey("dismissPlayerPartnerId"))throw new BusinessException(ErrorCode.PARAM_INVALID,"额外判定请先独立整理，不绑定原子替换");
        if(recruit && !extra && rules.intercept(game,player,card,payload,null))return new Acquisition(null,null);
        boolean needsReplacement=!team.canReceive(game,player,partner,null);
        Long replace=needsReplacement && payload.containsKey("dismissPlayerPartnerId")?PendingParameters.positive(payload,"dismissPlayerPartnerId"):null;
        if("THEFT_TRANSFER".equals(source) && needsReplacement)throw new BusinessException(ErrorCode.GAME_REWARD_CAPACITY,"请先按原费用整理伙伴栏");
        if(needsReplacement && replace==null){if(recruit)rules.recruitQuote(game,player,partner,payload);throw new BusinessException(ErrorCode.GAME_REWARD_CAPACITY,"伙伴栏不足，请先独立整理");}
        // 旧原子替换只在确需腾位时发生，移除后再按真实队伍重算资格与价格。
        if(replace!=null)roster.dismissForReplacement(game,player,replace);
        var quote=recruit?rules.recruitQuote(game,player,partner,payload):null;
        Set<Long> paid=new HashSet<>();if(quote!=null)quote.items().forEach(i->paid.add(n(i,"playerItemId")));
        requireCapacity(game,player,partner,null,paid);
        if(quote!=null && "SOCIAL_CHECK".equals(quote.method())){
            var payment=rules.payRecruit(game,player,partner,quote);var proof=new LinkedHashMap<String,Object>();proof.put("state","PREPARED");proof.put("rewardId",n(head,"id"));proof.put("cardId",n(card,"cardId"));proof.put("conditionIndex",quote.index());proof.put("partnerId",partner);proof.put("rule",quote.rule());proof.put("payment",payment);proof.put("request",payload);
            long effect=store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'PARTNER_RECRUIT_CHECK',?,'STATE',0,?,?,'ACTIVE')",game,player,key(head,card,quote.index()),json(proof),n(store.clock(game,player),"personal_turn_no"));
            var check=checks.createPartnerMethod(game,player,effect,quote.rule(),Map.of("rewardId",n(head,"id"),"cardId",n(card,"cardId"),"conditionIndex",quote.index(),"partnerId",partner,"payment",payment));proof.put("checkId",check.getId());store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE id=? AND game_id=?",json(proof),effect,game);return new Acquisition(payment,new PendingCheckVO(check));
        }
        var payment=quote==null?null:rules.payRecruit(game,player,partner,quote);roster.join(game,player,card,source);return new Acquisition(payment,null);
    }
    private void requireCapacity(long game,long player,long partner,Long replace,Set<Long> paid){String reason=itemState.rosterChangeReason(game,player,partner,replace,paid);if(reason!=null)throw new BusinessException(ErrorCode.GAME_REWARD_CAPACITY,PartnerRecruitmentRules.capacityText(reason));}
    public static String key(Map<String,Object> head,Map<String,Object> card,long index){return "RECRUIT:"+n(head,"id")+":"+n(card,"cardId")+":"+index;}
    public Map<String,Object> attempt(long game,Map<String,Object> head,Map<String,Object> card,Map<String,Object> payload){return store.optional("SELECT * FROM game_runtime_effect WHERE game_id=? AND source_code='PARTNER_RECRUIT_CHECK' AND source_key=?",game,key(head,card,payload.get("conditionIndex")==null?1:PendingParameters.positive(payload,"conditionIndex")));}
    public boolean contextValid(com.ariaplume.es.rule.check.entity.PendingGameCheck c){var row=store.optional("SELECT * FROM game_runtime_effect WHERE id=? AND game_id=? AND player_id=? AND source_code='PARTNER_RECRUIT_CHECK' AND status='ACTIVE'",c.getBusinessSourceId(),c.getGameId(),c.getPlayerId());if(row==null)return false;var proof=object(row.get("payload_json"));var head=queue.head(c.getGameId());var rule=object(proof.get("rule"));return head!=null && n(head,"id")==n(proof,"rewardId") && n(head,"player_id")==c.getPlayerId() && "PREPARED".equals(s(proof,"state")) && n(proof,"checkId")==c.getId() && objects(head.get("candidates_json")).stream().anyMatch(card->n(card,"cardId")==n(proof,"cardId") && n(card,"partnerId")==n(proof,"partnerId")) && Objects.equals(c.getAttributeType(),s(rule,"check_attribute_type")) && c.getDifficulty()==n(rule,"check_difficulty")-n(object(c.getPreparationJson()),"difficultyReduction")+n(object(c.getPreparationJson()),"cloudDifficultyModifier")+n(object(c.getPreparationJson()),"reviewDifficultyModifier");}
    public void checkFinished(com.ariaplume.es.rule.check.entity.PendingGameCheck c,boolean success){var row=store.one("SELECT * FROM game_runtime_effect WHERE id=? AND game_id=?",c.getBusinessSourceId(),c.getGameId());var proof=object(row.get("payload_json"));proof.put("state",success?"PASSED":"FAILED");store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE id=? AND game_id=?",json(proof),n(row,"id"),c.getGameId());if(success){var request=object(proof.get("request"));publicOperations.bindAction(c.getGameId(),c.getPlayerId(),"RECRUIT_PARTNER_FROM_OFFER",request);pending.resolve(c.getGameId(),c.getPlayerId(),request);}}
    public Map<String,Object> outcome(com.ariaplume.es.rule.check.entity.PendingGameCheck c){var row=store.one("SELECT payload_json FROM game_runtime_effect WHERE game_id=? AND id=?",c.getGameId(),c.getBusinessSourceId());var proof=object(row.get("payload_json"));var result=new LinkedHashMap<String,Object>();for(String key:List.of("rewardId","cardId","partnerId","conditionIndex","payment","playerPartnerId"))if(proof.containsKey(key))result.put(key,proof.get(key));result.put("businessType","PARTNER_METHOD");result.put("outcome",Boolean.TRUE.equals(proof.get("intercepted"))?"INTERCEPTED":Boolean.TRUE.equals(c.getSuccess())?"RECRUITED":"METHOD_FAILED");result.put("canRetryThisMethod",false);return result;}
    private PartnerRecruitPaymentVO payment(Map<String,Object> data){var cost=object(data.get("cost"));var ids=data.get("paidPlayerItemIds") instanceof List<?> list?list.stream().map(v->((Number)v).longValue()).toList():List.<Long>of();return new PartnerRecruitPaymentVO((int)n(data,"conditionIndex"),s(data,"method"),new PartnerRecruitPaymentVO.Cost(n(cost,"prestige"),n(cost,"coins"),n(cost,"social"),n(cost,"itemQuantity")),data.get("playerItemId") instanceof Number v?v.longValue():null,ids);}
}
