package com.ariaplume.es.game.engine.reward;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.partner.vo.PartnerDismissalAvailabilityVO;
import com.ariaplume.es.partner.vo.PartnerDismissalResultVO;
import com.ariaplume.es.partner.vo.PartnerRecruitPaymentVO;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineRewards {
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    public static final Set<String> ORGANIZE_ACTIONS=Set.of("EQUIP_ITEM","UNEQUIP_ITEM","DISCARD_ITEM","ABANDON_QUEST",EngineAdmission.DISMISS_PARTNER);
    private static final int DISMISSAL_COST=2;
    private static final String MISC_PAYMENT="ITEM_CATEGORY_SPEND";
    private static final Set<String> RECRUIT_METHODS=Set.of("DEFAULT_PRESTIGE","COINS_SPEND","LOWEST_EQUIV_PRESTIGE",MISC_PAYMENT);

    public record Block(String code,String text,ErrorCode error) {
        public BusinessException exception(){return new BusinessException(error,text);}
    }
    public boolean canAbandon(String kind){return Set.of("ITEM","PARTNER","TREASURE","OPTIONAL").contains(kind);}
    private final EngineStore store;
    private final EngineFacts facts;
    private final EngineDecks decks;
    private final com.ariaplume.es.game.engine.turn.EngineSettlement settlement;
    public EngineRewards(EngineStore store,EngineFacts facts,EngineDecks decks,com.ariaplume.es.game.engine.turn.EngineSettlement settlement){this.store=store;this.facts=facts;this.decks=decks;this.settlement=settlement;}
    public Map<String,Object> head(long gameId) {
        return store.optional("SELECT * FROM game_pending_reward WHERE game_id=? AND status='PENDING' ORDER BY queue_seq,id LIMIT 1",gameId);
    }
    public long enqueue(long gameId,long playerId,String kind,String source,Long sourceId,List<Map<String,Object>> candidates) {
        if(candidates.isEmpty())return 0;
        long seq=n(store.one("SELECT COALESCE(MAX(queue_seq),0)+1 AS next_seq FROM game_pending_reward WHERE game_id=?",gameId),"next_seq");
        long reward=store.insert("INSERT INTO game_pending_reward(game_id,player_id,queue_seq,kind,source_type,source_id,status,candidates_json,source_operation_id) VALUES(?,?,?,?,?,?,'PENDING',?,?)",
                gameId,playerId,seq,kind,source,sourceId,json(candidates),GameOperationEventScope.current().operationId());
        GameOperationEventScope.current().recordCreatedReward(playerId,reward);
        if(decks.unified(gameId)){
            var summaries=GameOperationEventScope.current().deckDraws(playerId).stream().filter(d->d.deckType().equals(kind)).toList();
            if(!summaries.isEmpty())store.changed("UPDATE game_pending_reward SET draw_summary_json=? WHERE id=? AND game_id=?",json(summaries.get(summaries.size()-1)),reward,gameId);
        }publicOperations.revealed(gameId,playerId,reward);return reward;
    }
    public long itemChoice(long gameId,long playerId,int count,String source,Long sourceId) {
        var cards=decks.unified(gameId)?decks.lifecycle().draw(gameId,DeckKind.ITEM,count,playerId,source):decks.drawItems(gameId,count);var candidates=new ArrayList<Map<String,Object>>();
        for(var card:cards) {
            candidates.add(Map.of("cardId",n(card,"id"),"itemId",n(card,"item_id")));
            store.changed("UPDATE game_item_card SET owner_player_id=? WHERE id=? AND game_id=? AND card_status='PENDING'",playerId,n(card,"id"),gameId);
            facts.event(gameId,playerId,"ITEM_REWARD_PENDING","ITEM_CARD",n(card,"id"),"ITEM",n(card,"item_id"),"SUCCESS","CARD_STATUS",null,Map.of("source",source,"fromStatus","DECK","toStatus","PENDING"));
        }
        return enqueue(gameId,playerId,"ITEM",source,sourceId,candidates);
    }
    public long treasureChoice(long gameId,long playerId,long cellId,int count) {
        store.config(gameId,ResourceKind.CELL,cellId);
        var point=store.one("SELECT * FROM game_cell_runtime WHERE game_id=? AND cell_id=?",gameId,cellId);
        if(n(point,"investigation_available")!=1)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"本局该调查格已封闭");
        var deck=new ArrayList<>(decks.unified(gameId)?decks.lifecycle().draw(gameId,DeckKind.TREASURE,count,playerId,"TREASURE_REWARD"):store.rows("SELECT * FROM game_investigation_card WHERE game_id=? AND card_status='DECK' ORDER BY id",gameId));if(!decks.unified(gameId))Collections.shuffle(deck,new java.security.SecureRandom());
        var candidates=new ArrayList<Map<String,Object>>();
        for(var card:deck.subList(0,Math.min(count,deck.size()))) {
            var config=store.admitted(gameId,ResourceKind.TREASURE,n(card,"investigation_card_id"));
            ResourceKind target=ResourceKind.valueOf(s(config,"target_type"));store.admitted(gameId,target,n(config,"target_id"));
            if(decks.unified(gameId))decks.lifecycle().transition(gameId,DeckKind.TREASURE,n(card,"id"),"DRAWN","DRAWN",Map.of("owner_player_id",playerId));
            else store.changed("UPDATE game_investigation_card SET card_status='DRAWN',owner_player_id=? WHERE id=? AND game_id=? AND card_status='DECK'",playerId,n(card,"id"),gameId);
            candidates.add(Map.of("cardId",n(card,"id"),"investigationCardId",n(config,"id")));
            facts.event(gameId,playerId,"INVESTIGATION_CARD_DRAWN","INVESTIGATION_CARD",n(card,"id"),"TREASURE",n(config,"id"),"SUCCESS","CARD_STATUS",null,Map.of("cellId",cellId,"fromStatus","DECK","toStatus","DRAWN"));
        }
        if(candidates.isEmpty())return 0;
        // 抽出真实卡后只关闭本局的这个格；全部放弃也不会重开。
        store.changed("UPDATE game_cell_runtime SET investigation_available=0 WHERE game_id=? AND cell_id=? AND investigation_available=1",gameId,cellId);
        return enqueue(gameId,playerId,"TREASURE","INVESTIGATION",cellId,candidates);
    }
    public String unavailable(long gameId,long playerId,String kind) {
        if(kind.equals("ITEM") && itemCount(gameId,playerId)>=capacity(gameId,playerId))return "负重已满，请先弃置旧道具或放弃奖励";
        if(kind.equals("PARTNER") && partnerCount(gameId,playerId)>=3)return "伙伴栏已满，领取时须选择付费替换旧伙伴，否则可放弃";
        return null;
    }
    public int itemCount(long gameId,long playerId) {return store.rows("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND location IN('HAND','EQUIPPED')",gameId,playerId).size();}
    public int capacity(long gameId,long playerId) {return (int)n(store.admitted(gameId,ResourceKind.CHARACTER,n(store.player(gameId,playerId),"initial_character_id")),"attr_strength");}
    public int partnerCount(long gameId,long playerId) {return store.rows("SELECT id FROM player_partner WHERE game_id=? AND player_id=? AND status IN('ACTIVE','PENDING_ACTIVE')",gameId,playerId).size();}

    public PartnerRecruitPaymentVO resolve(long gameId,long playerId,Map<String,Object> payload) {
        var head=head(gameId);
        if(head==null || n(head,"player_id")!=playerId || number(payload,"rewardId")!=n(head,"id"))throw new BusinessException(ErrorCode.GAME_REWARD_NOT_HEAD);
        boolean abandon=Boolean.TRUE.equals(payload.get("abandon"));
        var candidates=objects(head.get("candidates_json"));String kind=s(head,"kind");
        if(abandon && !canAbandon(kind))throw new BusinessException(ErrorCode.GAME_REWARD_ABANDON_FORBIDDEN);
        boolean recruit="PARTNER_RECRUIT".equals(s(head,"source_type"));
        if(payload.containsKey("playerItemId") && (!recruit || abandon))
            throw new BusinessException(ErrorCode.PARAM_INVALID,"只有杂物招募可提交playerItemId");
        long chosen=abandon ? -1 : recruit?positive(payload,"cardId"):number(payload,"cardId");
        var card=candidates.stream().filter(c->n(c,"cardId")==chosen).findFirst().orElse(null);
        if(!abandon && card==null)throw new BusinessException(ErrorCode.PARAM_INVALID,"选择不属于队首候选");
        if(!abandon && "FORCED_TARGET".equals(kind) && !forcedTargetValid(gameId,head,card))throw new BusinessException(ErrorCode.GAME_REWARD_TARGET_INVALID);
        var payment=(PartnerRecruitPaymentVO)null;
        if(!abandon) switch(kind) {
            case "ITEM" -> acquireItem(gameId,playerId,chosen,n(card,"itemId"),"PENDING",s(head,"source_type"));
            case "PARTNER" -> {
                if("PARTNER_RECRUIT".equals(s(head,"source_type")) && EngineAdmission.partnerRecruitment(store.state(gameId))
                        && !currentRecruitCard(gameId,head,card))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"该候选实卡已不可招募");
                payment=acquirePartner(gameId,playerId,card,payload,s(head,"source_type"));
            }
            case "TREASURE" -> acquireTreasure(gameId,playerId,card,payload);
            case "OPTIONAL","FORCED_TARGET" -> applyPayload(gameId,"FORCED_TARGET".equals(kind)?n(card,"targetPlayerId"):playerId,object(card.get("effectPayload")),s(head,"source_type"),n(head,"source_id"));
            default -> throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"待办类型尚未开放："+kind);
        }
        var returned=new ArrayList<Long>();
        for(var candidate:candidates) {
            if(!abandon && n(candidate,"cardId")==chosen)continue;
            if(decks.unified(gameId) && Set.of("ITEM","PARTNER","TREASURE").contains(kind)){returned.add(n(candidate,"cardId"));continue;}
            if(kind.equals("ITEM")) store.changed("UPDATE game_item_card SET card_status='DECK',owner_player_id=NULL WHERE id=? AND game_id=? AND card_status='PENDING'",n(candidate,"cardId"),gameId);
            if(kind.equals("PARTNER")) store.changed("UPDATE game_partner_card SET card_status='DECK',owner_player_id=NULL,offer_id=NULL,offer_slot_no=NULL WHERE id=? AND game_id=? AND card_status='OFFER'",n(candidate,"cardId"),gameId);
            if(kind.equals("TREASURE"))store.changed("UPDATE game_investigation_card SET card_status='DECK',owner_player_id=NULL WHERE id=? AND game_id=? AND card_status='DRAWN' AND owner_player_id=?",n(candidate,"cardId"),gameId,playerId);
            if(Set.of("ITEM","PARTNER","TREASURE").contains(kind))facts.event(gameId,playerId,"REWARD_CANDIDATE_RETURNED",kind+"_CARD",n(candidate,"cardId"),kind,null,"SUCCESS","CARD_STATUS",null,Map.of("rewardId",n(head,"id"),"source",s(head,"source_type")));
        }
        if(!returned.isEmpty())decks.lifecycle().returnCandidates(gameId,DeckKind.valueOf(kind),returned,kind.equals("PARTNER")?"OFFER":kind.equals("ITEM")?"PENDING":"DRAWN",playerId,s(head,"source_type"),n(head,"id"));
        if(kind.equals("PARTNER") && head.get("source_id")!=null)
            store.changed("UPDATE player_partner_offer SET status=? WHERE id=? AND game_id=? AND status='OPEN'",abandon?"RETURNED":"RESOLVED",n(head,"source_id"),gameId);
        store.changed("UPDATE game_pending_reward SET status=?,unavailable_reason=NULL WHERE id=? AND game_id=? AND status='PENDING'",abandon?"ABANDONED":"CLAIMED",n(head,"id"),gameId);
        publicOperations.reward(gameId,playerId,n(head,"id"),kind,abandon?null:card,abandon,payment);
        facts.event(gameId,playerId,abandon?"REWARD_ABANDONED":"REWARD_CLAIMED","REWARD",n(head,"id"),kind,chosen<0?null:chosen,"SUCCESS","REWARD_STATUS",null,Map.of("source",s(head,"source_type")));
        return payment;
    }
    public boolean currentRecruitCard(long game,Map<String,Object> head,Map<String,Object> candidate){
        return store.optional("""
                SELECT c.id FROM game_partner_card c JOIN player_partner_offer o ON o.id=c.offer_id AND o.game_id=c.game_id
                WHERE c.game_id=? AND o.id=? AND o.player_id=? AND o.status='OPEN' AND c.id=?
                  AND c.partner_id=? AND c.card_status='OFFER' AND c.owner_player_id=o.player_id
                """,game,n(head,"source_id"),n(head,"player_id"),n(candidate,"cardId"),n(candidate,"partnerId"))!=null;
    }
    public boolean forcedTargetValid(long game,Map<String,Object> head,Map<String,Object> candidate) {
        var target=store.optional("SELECT * FROM game_player WHERE game_id=? AND id=?",game,n(candidate,"targetPlayerId"));
        if(target==null)return false;
        var payload=object(candidate.get("effectPayload"));
        if(payload.get("requiredTag")!=null && !tag(store.config(game,ResourceKind.CELL,n(target,"current_cell_id")),s(payload,"requiredTag")))return false;
        if(Boolean.TRUE.equals(payload.get("ordinaryOnly")) && n(store.state(game),"is_extra")==1)return false;
        if(payload.get("resource")!=null && n(payload,"amount")<0) {
            String column=switch(s(payload,"resource")){case "COINS"->"coins";case "PRESTIGE"->"prestige";case "SOCIAL"->"current_social_points";case "SPEED"->"current_speed_points";default->throw new BusinessException(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,"强制效果资源未实现");};
            if(n(target,column)+n(payload,"amount")<0)return false;
        }
        return true;
    }
    public List<Map<String,Object>> legalForcedCandidates(long game,Map<String,Object> head) {
        return objects(head.get("candidates_json")).stream().filter(c->forcedTargetValid(game,head,c)).toList();
    }
    public String candidateCapacityReason(long game,Map<String,Object> head,Map<String,Object> candidate) {
        long player=n(head,"player_id");String kind=s(head,"kind");
        if("TREASURE".equals(kind))kind=s(store.admitted(game,ResourceKind.TREASURE,n(candidate,"investigationCardId")),"target_type");
        return unavailable(game,player,kind);
    }
    public String candidateExecutionReason(long game,Map<String,Object> head,Map<String,Object> candidate) {
        long player=n(head,"player_id");String kind=s(head,"kind"),source=s(head,"source_type");Long partner=null;
        if("FORCED_TARGET".equals(kind))return forcedTargetValid(game,head,candidate)?null:"该强制目标当前不合法";
        if("PARTNER".equals(kind))partner=n(candidate,"partnerId");
        if("TREASURE".equals(kind)) {
            var card=store.admitted(game,ResourceKind.TREASURE,n(candidate,"investigationCardId"));kind=s(card,"target_type");source="INVESTIGATION";
            if("PARTNER".equals(kind))partner=n(card,"target_id");else if(!"ITEM".equals(kind))return "该调查奖励尚未开放";
        }
        if(partner==null)return candidateCapacityReason(game,head,candidate);
        final long partnerId=partner;var p=store.player(game,player);
        if(holdsPartner(game,player,partnerId))return "已持有该伙伴";
        if(partnerCount(game,player)>=3 && n(p,"current_social_points")<2)return "伙伴栏已满且替换所需社交点不足";
        if(!"PARTNER_RECRUIT".equals(source))return null;
        if(recruitRules(game,partnerId,true).stream().anyMatch(rule->{
            var cost=cost(game,player,rule);
            return recruitRuleBlock(game,player,p,rule,cost)==null
                    && (cost.itemQuantity()==0 || miscHandBlock(cost,eligibleItems(game,player,rule).size())==null);
        }))return null;
        return "当前没有满足且可支付的招募条件";
    }
    private List<Map<String,Object>> recruitRules(long game,long partner,boolean admittedOnly) {
        return store.configs(game,ResourceKind.PARTNER_RECRUIT,admittedOnly).stream()
                .filter(r->n(r,"partner_id")==partner && (!admittedOnly || n(r,"enabled")==1))
                .sorted(Comparator.<Map<String,Object>>comparingLong(r->n(r,"sort_order")).thenComparingLong(r->n(r,"id"))).toList();
    }
    private PartnerRecruitPaymentVO.Cost cost(long game,long player,Map<String,Object> rule) {
        long prestige=n(rule,"cost_prestige");
        if(prestige>0 && EnginePartnerPassives.active(store,game,player,"CHEESE_SANDWICH"))prestige--;
        return new PartnerRecruitPaymentVO.Cost(prestige,n(rule,"cost_coins"),n(rule,"cost_social"),
                MISC_PAYMENT.equals(s(rule,"condition_type"))?n(rule,"required_item_quantity"):0);
    }
    private Block recruitRuleBlock(long game,long player,Map<String,Object> p,Map<String,Object> rule,PartnerRecruitPaymentVO.Cost cost) {
        String method=s(rule,"condition_type");
        if(n(rule,"enabled")!=1)return new Block("CONDITION_DISABLED","该招募方式已禁用",ErrorCode.GAME_RESOURCE_NOT_ADMITTED);
        if(Boolean.FALSE.equals(rule.get("runtime_enabled")))
            return new Block(Objects.toString(rule.get("unavailable_reason"),"CONDITION_DISABLED"),"该招募方式的依赖尚未开放",ErrorCode.GAME_RESOURCE_NOT_ADMITTED);
        if(!RECRUIT_METHODS.contains(method) || (MISC_PAYMENT.equals(method) && !EngineAdmission.partnerRecruitment(store.state(game))))
            return new Block("METHOD_NOT_ADMITTED","该招募方式尚未开放",ErrorCode.GAME_RESOURCE_NOT_ADMITTED);
        if("LOWEST_EQUIV_PRESTIGE".equals(method)) {
            int own=equivalentPrestige(game,player);
            for(var other:store.rows("SELECT id FROM game_player WHERE game_id=?",game))
                if(n(other,"id")!=player && equivalentPrestige(game,n(other,"id"))<own)
                    return new Block("NOT_LOWEST_EQUIVALENT_PRESTIGE","折合声望不是最低",ErrorCode.ACTION_NOT_AVAILABLE);
        }
        if(n(p,"prestige")<cost.prestige())return new Block("INSUFFICIENT_PRESTIGE","声望不足",ErrorCode.RESOURCE_NOT_ENOUGH);
        if(n(p,"coins")<cost.coins())return new Block("INSUFFICIENT_COINS","金币不足",ErrorCode.RESOURCE_NOT_ENOUGH);
        if(n(p,"current_social_points")<cost.social())return new Block("INSUFFICIENT_SOCIAL","社交点不足",ErrorCode.RESOURCE_NOT_ENOUGH);
        return null;
    }
    private Block miscHandBlock(PartnerRecruitPaymentVO.Cost cost,int eligibleCount) {
        return eligibleCount<cost.itemQuantity()
                ?new Block("NO_ELIGIBLE_ITEM","没有可消耗的手牌杂物",ErrorCode.RESOURCE_NOT_ENOUGH):null;
    }
    public List<Map<String,Object>> recruitOptions(long game,long player,Map<String,Object> head,Map<String,Object> candidate,boolean running,boolean pending) {
        long partner=n(candidate,"partnerId");boolean current=currentRecruitCard(game,head,candidate);
        var indexes=new HashMap<Long,Integer>();
        for(var rule:recruitRules(game,partner,true))indexes.put(n(rule,"id"),indexes.size()+1);
        var p=store.player(game,player);
        boolean full=partnerCount(game,player)>=3;
        boolean owned=holdsPartner(game,player,partner);
        var options=new ArrayList<Map<String,Object>>();
        for(var rule:recruitRules(game,partner,false)) {
            Integer index=indexes.get(n(rule,"id"));
            var cost=cost(game,player,rule);
            String method=s(rule,"condition_type");
            boolean misc=MISC_PAYMENT.equals(method);
            var hand=misc?eligibleItems(game,player,rule):List.<Map<String,Object>>of();
            Block requirement=recruitRuleBlock(game,player,p,rule,cost);
            if(requirement==null && misc)requirement=miscHandBlock(cost,hand.size());
            if(requirement==null && index==null)requirement=new Block("METHOD_NOT_ADMITTED","该招募方式尚未开放",ErrorCode.GAME_RESOURCE_NOT_ADMITTED);
            var option=new LinkedHashMap<>(rule);
            option.put("conditionIndex",index);
            option.put("method",method);
            option.put("conditionSatisfied",requirement==null);
            option.put("requiresOrganization",full && requirement==null && !owned);
            Block block=requirement;
            if(!running)block=new Block("GAME_NOT_RUNNING","对局已结束",ErrorCode.ACTION_NOT_AVAILABLE);
            else if(pending)block=new Block("CHECK_ROLL_PENDING","先完成待掷骰判定",ErrorCode.CHECK_ROLL_PENDING);
            else if(!current)block=new Block("CANDIDATE_UNAVAILABLE","该候选实卡已不可招募",ErrorCode.ACTION_NOT_AVAILABLE);
            else if(block==null && owned)block=new Block("PARTNER_ALREADY_OWNED","已持有该伙伴",ErrorCode.ACTION_NOT_AVAILABLE);
            else if(block==null && full)block=new Block("PARTNER_ROSTER_FULL","条件已满足，请先遣散一位伙伴",ErrorCode.GAME_REWARD_CAPACITY);
            option.put("canExecute",block==null);
            option.put("unavailableReasonCode",block==null?null:block.code());
            option.put("unavailableReason",block==null?null:block.text());
            option.put("cost",cost);
            var display=new ArrayList<String>();
            if("DEFAULT_PRESTIGE".equals(method) || cost.prestige()>0)display.add(cost.prestige()+" 声望");
            if(cost.coins()>0)display.add(cost.coins()+" 金币");
            if(cost.social()>0)display.add(cost.social()+" 社交");
            if(n(rule,"required_item_quantity")>0){
                String name=rule.get("required_item_id")==null?Objects.toString(rule.get("required_item_category"),"指定道具"):
                        s(store.config(game,ResourceKind.ITEM,n(rule,"required_item_id")),"item_name");
                display.add((n(rule,"consume_item")==1?"消耗 ":"持有 ")+n(rule,"required_item_quantity")+" 件"+name);
            }
            if("LOWEST_EQUIV_PRESTIGE".equals(method))display.add("折合声望最低（允许并列）");
            option.put("displayText",String.join("，",display));
            var requirements=new LinkedHashMap<String,Object>();
            requirements.put("lowestEquivalentPrestige","LOWEST_EQUIV_PRESTIGE".equals(method));
            var item=new LinkedHashMap<String,Object>();
            item.put("itemId",rule.get("required_item_id"));item.put("itemCategory",rule.get("required_item_category"));
            item.put("quantity",n(rule,"required_item_quantity"));item.put("consumed",n(rule,"consume_item")==1);
            requirements.put("item",n(rule,"required_item_quantity")==0?null:item);
            option.put("requirements",requirements);
            option.put("eligibleItems",hand);
            option.put("ineligibleItems",misc?recruitItems(game,player,rule,"EQUIPPED").stream().map(ref->{
                var itemView=new LinkedHashMap<>(ref);
                itemView.put("unavailableReasonCode","ITEM_EQUIPPED");
                itemView.put("unavailableReason","已装备，不能作为招募支付");
                return itemView;
            }).toList():List.of());
            options.add(option);
        }
        return options;
    }
    private List<Map<String,Object>> eligibleItems(long game,long player,Map<String,Object> rule) {
        return recruitItems(game,player,rule,"HAND");
    }
    private List<Map<String,Object>> recruitItems(long game,long player,Map<String,Object> rule,String location) {
        var items=new ArrayList<Map<String,Object>>();
        // 两张表分别校验同一状态，避免依赖旧表的字符排序规则相同。
        for(var row:store.rows("""
                SELECT p.id,p.item_id,p.item_card_id FROM player_item p
                JOIN game_item_card c ON c.id=p.item_card_id AND c.game_id=p.game_id AND c.player_item_id=p.id
                    AND c.owner_player_id=p.player_id AND c.item_id=p.item_id
                WHERE p.game_id=? AND p.player_id=? AND p.location=? AND c.card_status=? ORDER BY p.id
                """,game,player,location,location)) {
            var config=store.admitted(game,ResourceKind.ITEM,n(row,"item_id"));
            if(!Objects.equals(s(rule,"required_item_category"),s(config,"item_category")))continue;
            items.add(Map.of("playerItemId",n(row,"id"),"itemId",n(row,"item_id"),"itemName",s(config,"item_name"),
                    "location",location,"gameItemCardId",n(row,"item_card_id")));
        }
        return items;
    }
    private boolean holdsPartner(long game,long player,long partner) {
        return store.optional("SELECT id FROM player_partner WHERE game_id=? AND player_id=? AND partner_id=? AND status IN('ACTIVE','PENDING_ACTIVE') LIMIT 1",game,player,partner)!=null;
    }
    public void resolveOfflineHead(long game,long player) {
        var head=head(game);if(head==null || n(head,"player_id")!=player)throw new BusinessException(ErrorCode.GAME_REWARD_NOT_HEAD);
        if(!"FORCED_TARGET".equals(s(head,"kind"))){resolve(game,player,Map.of("rewardId",n(head,"id"),"abandon",true));return;}
        var legal=legalForcedCandidates(game,head);
        if(!legal.isEmpty()) {
            var chosen=legal.get(new java.security.SecureRandom().nextInt(legal.size()));resolve(game,player,Map.of("rewardId",n(head,"id"),"cardId",n(chosen,"cardId")));return;
        }
        // 无合法目标是明确的系统跳过，不伪造玩家放弃或一次成功执行。
        store.changed("UPDATE game_pending_reward SET status='SKIPPED',unavailable_reason='NO_LEGAL_TARGET' WHERE id=? AND game_id=? AND status='PENDING'",n(head,"id"),game);
        facts.event(game,player,"REWARD_EXECUTION_SKIPPED","REWARD",n(head,"id"),"FORCED_TARGET",null,"NO_LEGAL_TARGET","REWARD_STATUS",null,Map.of("source",s(head,"source_type")));
    }
    private void acquireTreasure(long gameId,long playerId,Map<String,Object> card,Map<String,Object> payload) {
        var config=store.admitted(gameId,ResourceKind.TREASURE,n(card,"investigationCardId"));
        String target=s(config,"target_type");long targetId=n(config,"target_id");
        if("ITEM".equals(target)) {
            var item=store.admitted(gameId,ResourceKind.ITEM,targetId);
            if(itemCount(gameId,playerId)>=capacity(gameId,playerId))throw new BusinessException(ErrorCode.GAME_REWARD_CAPACITY);
            long instance=store.insert("INSERT INTO player_item(game_id,player_id,item_id,location,source_tag) VALUES(?,?,?,'HAND','INVESTIGATION')",gameId,playerId,targetId);
            facts.event(gameId,playerId,"ITEM_ACQUIRED","PLAYER_ITEM",instance,"ITEM",targetId,"SUCCESS","ITEM",1,Map.of("source","INVESTIGATION","gameInvestigationCardId",n(card,"cardId"),"itemCode",Objects.toString(item.get("item_code"),"ITEM:"+targetId)));
        }else if("PARTNER".equals(target)) {
            var partnerCard=new LinkedHashMap<String,Object>(card);partnerCard.put("partnerId",targetId);acquirePartner(gameId,playerId,partnerCard,payload,"INVESTIGATION");
        }else throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"调查任务/Boss奖励尚未准入，保留待办等待后续批次");
        if(decks.unified(gameId))decks.lifecycle().transition(gameId,DeckKind.TREASURE,n(card,"cardId"),"DRAWN","RESOLVED",Map.of("owner_player_id",playerId));
        else store.changed("UPDATE game_investigation_card SET card_status='RESOLVED' WHERE id=? AND game_id=? AND owner_player_id=? AND card_status='DRAWN'",n(card,"cardId"),gameId,playerId);
    }

    public void applyPayload(long gameId,long playerId,Map<String,Object> payload,String source,long sourceId) {
        if(Boolean.TRUE.equals(payload.get("ordinaryOnly")) && n(store.state(gameId),"is_extra")==1)return;
        if(payload.get("requiredTag")!=null && !tag(store.config(gameId,ResourceKind.CELL,n(store.player(gameId,playerId),"current_cell_id")),s(payload,"requiredTag")))return;
        if(payload.get("resource")!=null)facts.resource(gameId,playerId,s(payload,"resource"),(int)n(payload,"amount"),source,Map.of("effectId",sourceId));
        if(payload.get("drawItems")!=null)itemChoice(gameId,playerId,(int)n(payload,"drawItems"),source,sourceId);
        if(Boolean.TRUE.equals(payload.get("extraTurn")))store.insert("INSERT INTO game_extra_turn_qualification(game_id,player_id,source_code,source_key,priority,status) VALUES(?,?,?,?,?,'QUEUED')",gameId,playerId,source,"EFFECT:"+sourceId+":"+n(store.clock(gameId,playerId),"personal_turn_no"),(int)n(payload,"priority"));
        if(Boolean.TRUE.equals(payload.get("skipCurrent")))store.changed("UPDATE game_engine_state SET phase='END',phase_cursor=0 WHERE game_id=?",gameId);
        if(payload.get("skipNext") instanceof Number turns)store.changed("UPDATE game_player_runtime SET skip_turns=skip_turns+? WHERE game_id=? AND player_id=?",turns.intValue(),gameId,playerId);
        if(Boolean.TRUE.equals(payload.get("specialWin"))) {
            var winner=new com.ariaplume.es.game.entity.GamePlayer();winner.setId(playerId);winner.setUserId(n(store.player(gameId,playerId),"user_id"));settlement.finishGameImmediately(gameId,winner,null,"特殊直接胜利");
        }
    }

    public long acquireItem(long gameId,long playerId,long cardId,long itemId,String before,String source) {
        store.admitted(gameId,ResourceKind.ITEM,itemId);
        if(itemCount(gameId,playerId)>=capacity(gameId,playerId))throw new BusinessException(ErrorCode.GAME_REWARD_CAPACITY);
        long instance=store.insert("INSERT INTO player_item(game_id,player_id,item_id,item_card_id,location,source_tag) VALUES(?,?,?,?,'HAND',?)",gameId,playerId,itemId,cardId,source);
        if(decks.unified(gameId)){var bind=new LinkedHashMap<String,Object>();bind.put("owner_player_id",playerId);bind.put("player_item_id",instance);bind.put("shop_shelf_id",null);decks.lifecycle().transition(gameId,DeckKind.ITEM,cardId,before,"HAND",bind);}
        else store.changed("UPDATE game_item_card SET card_status='HAND',owner_player_id=?,player_item_id=?,shop_shelf_id=NULL WHERE id=? AND game_id=? AND card_status=?",playerId,instance,cardId,gameId,before);
        facts.event(gameId,playerId,"ITEM_ACQUIRED","PLAYER_ITEM",instance,"ITEM",itemId,"SUCCESS","ITEM",1,
                Map.of("source",source,"playerItemId",instance,"gameItemCardId",cardId,"fromStatus",before,"toStatus","HAND"));
        return instance;
    }
    private PartnerRecruitPaymentVO acquirePartner(long gameId,long playerId,Map<String,Object> card,Map<String,Object> payload,String source) {
        long partnerId=n(card,"partnerId");var partner=store.admitted(gameId,ResourceKind.PARTNER,partnerId);
        if(holdsPartner(gameId,playerId,partnerId))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"已持有该伙伴");
        if(!decks.unified(gameId) && !store.rows("SELECT id FROM player_partner WHERE game_id=? AND player_id=? AND partner_id=?",gameId,playerId,partnerId).isEmpty())throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"旧批次不允许再次招募同名伙伴");
        boolean recruit=source.equals("PARTNER_RECRUIT");
        boolean replacing=partnerCount(gameId,playerId)>=3;
        if(recruit && replacing && !payload.containsKey("dismissPlayerPartnerId") && EngineAdmission.partnerRecruitment(store.state(gameId)))
            recruitQuote(gameId,playerId,partnerId,payload);
        if(replacing) {
            if(!payload.containsKey("dismissPlayerPartnerId") && EngineAdmission.partnerRecruitment(store.state(gameId)))
                throw new BusinessException(ErrorCode.GAME_REWARD_CAPACITY,"伙伴栏已满，请先遣散一位伙伴");
            dismissForReplacement(gameId,playerId,number(payload,"dismissPlayerPartnerId"));
        }
        var payment=recruit?payRecruit(gameId,playerId,partnerId,payload):null;
        long effective=n(store.clock(gameId,playerId),"personal_turn_no")+1;
        boolean investigation=source.equals("INVESTIGATION");
        long instance=store.insert("INSERT INTO player_partner(game_id,player_id,partner_id,partner_card_id,status,effective_turn_seq) VALUES(?,?,?,?,'PENDING_ACTIVE',NULL)",gameId,playerId,partnerId,investigation?null:n(card,"cardId"));
        store.changed("INSERT INTO game_partner_activation(player_partner_id,game_id,player_id,effective_personal_turn) VALUES(?,?,?,?)",instance,gameId,playerId,effective);
        if(!investigation){if(decks.unified(gameId)){var bind=new LinkedHashMap<String,Object>();bind.put("owner_player_id",playerId);bind.put("player_partner_id",instance);bind.put("offer_id",null);bind.put("offer_slot_no",null);decks.lifecycle().transition(gameId,DeckKind.PARTNER,n(card,"cardId"),"OFFER","PLAYER",bind);}else store.changed("UPDATE game_partner_card SET card_status='PLAYER',owner_player_id=?,player_partner_id=?,offer_id=NULL,offer_slot_no=NULL WHERE id=? AND game_id=? AND card_status='OFFER'",playerId,instance,n(card,"cardId"),gameId);}
        facts.event(gameId,playerId,"PARTNER_RECRUITED","PLAYER_PARTNER",instance,"PARTNER",partnerId,"SUCCESS","PARTNER_STATUS",1,
                Map.of("source",source,investigation?"gameInvestigationCardId":"gamePartnerCardId",n(card,"cardId"),"partnerCode",s(partner,"partner_code"),"effectivePersonalTurn",effective));
        return payment;
    }
    public Block dismissalTiming(Map<String,Object> state,Map<String,Object> head,long player,boolean running,boolean pending) {
        if(!running)return new Block("GAME_NOT_RUNNING","对局已结束",ErrorCode.ACTION_NOT_AVAILABLE);
        if(n(state,"current_player_id")!=player)return new Block("NOT_CURRENT_PLAYER","只可在本人回合遣散伙伴",ErrorCode.GAME_PHASE_BLOCKED);
        if(s(state,"paused_reason")!=null)return new Block("GAME_PAUSED","对局暂停，等待重连",ErrorCode.GAME_PHASE_BLOCKED);
        if(head!=null && n(head,"player_id")!=player)return new Block("REWARD_OWNED_BY_OTHER","等待其他玩家处理队首",ErrorCode.GAME_PHASE_BLOCKED);
        if(head==null && !"MIDDLE".equals(s(state,"phase")))return new Block("PHASE_BLOCKED","服务端正在处理回合阶段",ErrorCode.GAME_PHASE_BLOCKED);
        if(pending)return new Block("CHECK_ROLL_PENDING","先完成待掷骰判定",ErrorCode.CHECK_ROLL_PENDING);
        return null;
    }
    private Block dismissalBalance(Map<String,Object> p) {
        return n(p,"current_social_points")<DISMISSAL_COST
                ? new Block("INSUFFICIENT_SOCIAL","遣散伙伴需要2社交点",ErrorCode.RESOURCE_NOT_ENOUGH) : null;
    }
    public PartnerDismissalAvailabilityVO dismissalAvailability(Block timing,boolean hasPartner,Map<String,Object> p) {
        Block block=timing;
        if(block==null && !hasPartner)block=new Block("NO_PARTNER_TO_DISMISS","没有可遣散的伙伴",ErrorCode.ACTION_NOT_AVAILABLE);
        if(block==null)block=dismissalBalance(p);
        return new PartnerDismissalAvailabilityVO(block==null,block==null?null:block.code(),block==null?null:block.text(),DISMISSAL_COST);
    }
    public PartnerDismissalResultVO dismiss(long game,long player,long instance) {
        var owned=dismissiblePartner(game,player,instance);
        Block balance=dismissalBalance(store.player(game,player));
        if(balance!=null)throw balance.exception();
        dismissOwned(game,player,owned,"PLAYER_DISMISSAL");
        return new PartnerDismissalResultVO(instance,n(owned,"partner_id"),"DISMISSED",DISMISSAL_COST,
                (int)n(store.player(game,player),"current_social_points"));
    }
    public void dismissForReplacement(long game,long player,long instance){
        dismissOwned(game,player,dismissiblePartner(game,player,instance),"RECRUIT_REPLACEMENT");
    }
    private Map<String,Object> dismissiblePartner(long game,long player,long instance) {
        var owned=store.optional("SELECT * FROM player_partner WHERE game_id=? AND player_id=? AND id=? AND status IN('ACTIVE','PENDING_ACTIVE')",game,player,instance);
        if(owned==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"该伙伴实例不属于你，或已离队");
        return owned;
    }
    private void dismissOwned(long game,long player,Map<String,Object> owned,String source) {
        long instance=n(owned,"id");
        facts.resource(game,player,"SOCIAL",-DISMISSAL_COST,source,Map.of("playerPartnerId",instance));
        store.changed("UPDATE player_partner SET status='DISMISSED' WHERE id=? AND player_id=? AND game_id=? AND status IN('ACTIVE','PENDING_ACTIVE')",instance,player,game);
        if(owned.get("partner_card_id")!=null){if(decks.unified(game))decks.lifecycle().discard(game,DeckKind.PARTNER,n(owned,"partner_card_id"),"PLAYER",player,source,Map.of("playerPartnerId",instance));else store.changed("UPDATE game_partner_card SET card_status='DECK',owner_player_id=NULL,player_partner_id=NULL WHERE game_id=? AND id=?",game,n(owned,"partner_card_id"));}
        facts.event(game,player,"PARTNER_DISMISSED","PLAYER_PARTNER",instance,"PARTNER",n(owned,"partner_id"),"SUCCESS","PARTNER_STATUS",-1,Map.of("source",source));
    }
    private record RecruitQuote(int index,String method,PartnerRecruitPaymentVO.Cost cost,Map<String,Object> item) {}
    private RecruitQuote recruitQuote(long gameId,long playerId,long partnerId,Map<String,Object> payload) {
        var options=recruitRules(gameId,partnerId,true);
        Object selection=payload.get("conditionIndex");
        if(selection!=null && !(selection instanceof Integer || selection instanceof Long))throw new BusinessException(ErrorCode.PARAM_INVALID,"招募条件编号必须是整数");
        long index=selection==null?1:((Number)selection).longValue();
        if(index<1 || index>options.size())throw new BusinessException(ErrorCode.PARAM_INVALID,"招募条件编号无效");
        var rule=options.get((int)index-1);
        var cost=cost(gameId,playerId,rule);String method=s(rule,"condition_type");
        Block block=recruitRuleBlock(gameId,playerId,store.player(gameId,playerId),rule,cost);
        if(block!=null)throw block.exception();
        Map<String,Object> item=null;
        if(MISC_PAYMENT.equals(method)){
            var hand=eligibleItems(gameId,playerId,rule);
            if(payload.containsKey("playerItemId")){
                long itemId=positive(payload,"playerItemId");
                item=hand.stream().filter(i->n(i,"playerItemId")==itemId).findFirst()
                        .orElseThrow(()->new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"选定杂物已不在可提交的手牌中"));
            }
            block=miscHandBlock(cost,hand.size());
            if(block!=null)throw block.exception();
        }else if(payload.containsKey("playerItemId"))throw new BusinessException(ErrorCode.PARAM_INVALID,"只有杂物招募可提交playerItemId");
        return new RecruitQuote((int)index,method,cost,item);
    }
    private PartnerRecruitPaymentVO payRecruit(long gameId,long playerId,long partnerId,Map<String,Object> payload) {
        var quote=recruitQuote(gameId,playerId,partnerId,payload);var cost=quote.cost();
        Long paidItem=null;
        if(MISC_PAYMENT.equals(quote.method())){
            long item=positive(payload,"playerItemId");var selected=quote.item();
            store.changed("UPDATE player_item SET location='DISCARD' WHERE game_id=? AND player_id=? AND id=? AND location='HAND'",gameId,playerId,item);
            decks.lifecycle().discard(gameId,DeckKind.ITEM,n(selected,"gameItemCardId"),"HAND",playerId,"PARTNER_RECRUIT_PAYMENT",Map.of("playerItemId",item,"partnerId",partnerId));
            facts.event(gameId,playerId,"ITEM_DISCARDED","PLAYER_ITEM",item,"ITEM",n(selected,"itemId"),"SUCCESS","ITEM_LOCATION",null,
                    Map.of("source","PARTNER_RECRUIT_PAYMENT","gameItemCardId",n(selected,"gameItemCardId"),"fromLocation","HAND","toLocation","DISCARD","partnerId",partnerId));
            paidItem=item;
        }
        facts.resource(gameId,playerId,"PRESTIGE",-Math.toIntExact(cost.prestige()),"PARTNER_RECRUIT",Map.of("partnerId",partnerId));
        facts.resource(gameId,playerId,"COINS",-Math.toIntExact(cost.coins()),"PARTNER_RECRUIT",Map.of("partnerId",partnerId));
        facts.resource(gameId,playerId,"SOCIAL",-Math.toIntExact(cost.social()),"PARTNER_RECRUIT",Map.of("partnerId",partnerId));
        return new PartnerRecruitPaymentVO(quote.index(),quote.method(),cost,paidItem);
    }
    public int equivalentPrestige(long gameId,long playerId) {
        int value=(int)n(store.player(gameId,playerId),"prestige");
        for(var owned:store.rows("SELECT partner_id FROM player_partner WHERE game_id=? AND player_id=? AND status IN('ACTIVE','PENDING_ACTIVE')",gameId,playerId)) {
            var costs=store.configs(gameId,ResourceKind.PARTNER_RECRUIT,false).stream().filter(c->n(c,"partner_id")==n(owned,"partner_id") && "DEFAULT_PRESTIGE".equals(s(c,"condition_type"))).toList();
            if(costs.isEmpty())throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"伙伴基础招募声望缺失");
            value+=(int)n(costs.get(0),"cost_prestige");
        }
        value+=4*store.rows("SELECT id FROM game_investigation_card WHERE game_id=? AND owner_player_id=? AND card_status='RESOLVED'",gameId,playerId).size();
        return value;
    }
    public static long number(Map<String,Object> payload,String key) {
        Object value=payload.get(key);
        if(!(value instanceof Number n))throw new BusinessException(ErrorCode.PARAM_INVALID,"缺少整数参数："+key);
        return n.longValue();
    }
    public static long positive(Map<String,Object> payload,String key) {
        Object v=payload.get(key);
        if((v instanceof Integer || v instanceof Long) && ((Number)v).longValue()>0)return ((Number)v).longValue();
        throw new BusinessException(ErrorCode.PARAM_INVALID,key+"必须是正整数");
    }
}
