package com.ariaplume.es.game.engine.pending;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.partner.vo.PartnerRecruitPaymentVO;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
@Service
public class PendingBusinessHandlers {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.relics.RelicEffects relics;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.partner.PartnerRecruitment recruitment;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.partner.PartnerTeam team;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.resource.EngineItemState itemState;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.partner.PartnerRecruitmentRules recruitmentRules;
    @org.springframework.beans.factory.annotation.Autowired private PendingOrganization organization;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.resource.EngineInventory inventory;

    @org.springframework.beans.factory.annotation.Autowired private EngineStore store;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineFacts facts;
    @org.springframework.beans.factory.annotation.Autowired private EngineDecks decks;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.action.PartnerRosterService roster;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.reward.EngineItemChoices itemChoices;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.skill.SkillDispatcher characters;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.theft.EngineTheft theft;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.theft.EngineTheftPenalty theftPenalty;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.EnginePartnerToken token;
    @org.springframework.beans.factory.annotation.Autowired private PendingEffects pendingEffects;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    public PendingHandling item(PendingRequest r){if(!r.abandon())inventory.acquireItem(r.game(),r.player(),n(r.card(),"cardId"),n(r.card(),"itemId"),"PENDING",r.source());return finishSelection(r,null);}
    private PendingHandling intercepted(PendingRequest r){var unchosen=r.candidates().stream().filter(card->n(card,"cardId")!=n(r.card(),"cardId")).map(card->n(card,"cardId")).toList();if(!unchosen.isEmpty())decks.lifecycle().returnCandidates(r.game(),DeckKind.PARTNER,unchosen,"OFFER",r.player(),r.source(),r.id());store.changed("UPDATE player_partner_offer SET status='RESOLVED' WHERE game_id=? AND id=? AND status='OPEN'",r.game(),n(r.head(),"source_id"));PendingContext.finish(r.game(),r.id(),"TRANSFERRED",false,null);var selected=store.one("SELECT card_status FROM game_partner_card WHERE game_id=? AND id=?",r.game(),n(r.card(),"cardId"));com.ariaplume.es.history.service.GameOperationEventScope.current().recordPlayerMessage("OFFER".equals(s(selected,"card_status"))?"候选已转交反派待领取，未加入你的队伍":"候选已退回牌堆，反派获得声望；未加入你的队伍");return PendingContext.outcome(null);}
    public PendingHandling partnerOffer(PendingRequest r){if(r.abandon())return finishSelection(r,null);var acquired=recruitment.acquire(r.game(),r.player(),r.card(),r.payload(),r.source());if(acquired.pendingCheck()!=null)return PendingContext.outcome(acquired);if("PARTNER_RECRUIT".equals(r.source()) && n(store.one("SELECT owner_player_id FROM game_partner_card WHERE game_id=? AND id=?",r.game(),n(r.card(),"cardId")),"owner_player_id")!=r.player())return intercepted(r);return finishSelection(r,acquired.payment());}
    public PendingHandling transfer(PendingRequest r){if(r.candidates().size()!=1)throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"偷窃领取待办必须只含已转移的一张实卡");if(r.abandon()){decks.lifecycle().discard(r.game(),DeckKind.valueOf(r.kind()),n(r.candidates().get(0),"cardId"),"PENDING",r.player(),"THEFT_REWARD_ABANDONED",Map.of("theftId",n(r.head(),"source_id")));PendingContext.finish(r.game(),r.id(),"ABANDONED",false,null);facts.event(r.game(),r.player(),"REWARD_ABANDONED","REWARD",r.id(),r.kind(),n(r.candidates().get(0),"cardId"),"SUCCESS",null,null,Map.of("source","THEFT_TRANSFER"));PendingContext.afterClose(()->theft.received(r.game(),r.player(),r.head(),true));return PendingContext.outcome(null);}if("QUEST".equals(r.kind()))return quest(r);if("ITEM".equals(r.kind()))inventory.acquireItem(r.game(),r.player(),n(r.card(),"cardId"),n(r.card(),"itemId"),"PENDING",r.source());else recruitment.acquire(r.game(),r.player(),r.card(),r.payload(),r.source());return finishSelection(r,null);}
    public PendingHandling quest(PendingRequest r){if(!r.abandon())itemChoices.resolve(r.game(),r.player(),r.head(),r.card());return finishSelection(r,null);}
    public PendingHandling paper(PendingRequest r){if(!r.abandon())return quest(r);if(r.candidates().size()!=1)throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"纸笔队首必须为一张任务实卡");decks.lifecycle().discard(r.game(),DeckKind.QUEST,n(r.candidates().get(0),"cardId"),"PENDING",r.player(),"PAPER_PEN_ABANDONED",Map.of("fromPlayerQuestId",n(r.head(),"source_id")));PendingContext.finish(r.game(),r.id(),"ABANDONED",false,null);facts.event(r.game(),r.player(),"REWARD_ABANDONED","REWARD",r.id(),"QUEST",n(r.candidates().get(0),"cardId"),"SUCCESS","REWARD_STATUS",null,Map.of("source",r.source()));return PendingContext.outcome(null);}
    public PendingHandling itemChoice(PendingRequest r){if(!r.abandon())itemChoices.resolve(r.game(),r.player(),r.head(),r.card());return finishSelection(r,null);}
    public PendingHandling character(PendingRequest r){characters.resolveStart(r.game(),r.player(),r.card());return finishSelection(r,null);}
    public PendingHandling organize(PendingRequest r){organization.resolve(r.game(),r.player(),r.card());return PendingContext.outcome(null);}
    public PendingHandling token(PendingRequest r){token.resolve(r.game(),r.player(),r.head(),r.card(),r.abandon());return PendingContext.outcome(null);}
    public PendingHandling penalty(PendingRequest r){theftPenalty.resolve(r.game(),r.player(),r.head(),r.card(),r.abandon(),false);return PendingContext.outcome(null);}
    public PendingHandling theftSelection(PendingRequest r){theft.select(r.game(),r.player(),r.head(),r.card(),r.abandon());return PendingContext.outcome(null);}
    public PendingHandling optional(PendingRequest r){if(!r.abandon())pendingEffects.applyPayload(r.game(),r.player(),object(r.card().get("effectPayload")),r.source(),n(r.head(),"source_id"));return finishSelection(r,null);}
    public PendingHandling forced(PendingRequest r){if(!pendingEffects.forcedTargetValid(r.game(),r.head(),r.card()))throw new BusinessException(ErrorCode.GAME_REWARD_TARGET_INVALID);pendingEffects.applyPayload(r.game(),n(r.card(),"targetPlayerId"),object(r.card().get("effectPayload")),r.source(),n(r.head(),"source_id"));return finishSelection(r,null);}
    private PendingHandling finishSelection(PendingRequest r,PartnerRecruitPaymentVO payment){var returned=new ArrayList<Long>();for(var card:r.candidates())if(r.abandon() || n(card,"cardId")!=n(r.card(),"cardId"))if(Set.of("ITEM","PARTNER","QUEST").contains(r.kind()))returned.add(n(card,"cardId"));if(!returned.isEmpty())decks.lifecycle().returnCandidates(r.game(),DeckKind.valueOf(r.kind()),returned,"PARTNER".equals(r.kind())?"OFFER":"PENDING",r.player(),r.source(),r.id());if("PARTNER".equals(r.kind()) && r.head().get("source_id")!=null && "PARTNER_RECRUIT".equals(r.source()))store.changed("UPDATE player_partner_offer SET status=? WHERE id=? AND game_id=? AND status='OPEN'",r.abandon()?"RETURNED":"RESOLVED",n(r.head(),"source_id"),r.game());PendingContext.finish(r.game(),r.id(),r.abandon()?"ABANDONED":"CLAIMED",true,null);PendingContext.afterClose(()->{if(PendingQueue.publicKind(r.kind()) && !"THEFT_TRANSFER".equals(r.source()))publicOperations.reward(r.game(),r.player(),r.id(),r.kind(),r.abandon()?null:r.card(),r.abandon(),payment);facts.event(r.game(),r.player(),r.abandon()?"REWARD_ABANDONED":"REWARD_CLAIMED","REWARD",r.id(),r.kind(),r.abandon()?null:n(r.card(),"cardId"),"SUCCESS","REWARD_STATUS",null,Map.of("source",r.source()));if("THEFT_TRANSFER".equals(r.source()))theft.received(r.game(),r.player(),r.head(),r.abandon());});return PendingContext.outcome(payment);}
    public List<Map<String,Object>> legalTargets(long game,Map<String,Object> head){return pendingEffects.legalForcedCandidates(game,head);}
    public void skip(long game,long player,Map<String,Object> head){PendingContext.finish(game,n(head,"id"),"SKIPPED",true,"NO_LEGAL_TARGET");facts.event(game,player,"REWARD_EXECUTION_SKIPPED","REWARD",n(head,"id"),"FORCED_TARGET",null,"NO_LEGAL_TARGET","REWARD_STATUS",null,Map.of("source",s(head,"source_type")));}
    public void refreshOrganization(long game){organization.refresh(game);}
    public List<Map<String,Object>> organizeTargets(long game,long player){return organization.targets(game,player);}
    public void refreshItemChoices(long game){itemChoices.refreshStartHead(game);}
    public String candidateExecutionReason(long game,Map<String,Object> head,Map<String,Object> candidate) {
        long player=n(head,"player_id");String kind=s(head,"kind"),source=s(head,"source_type");Long partner=null;
        if("PARTNER_QUEST_CHOICE".equals(source) && "PARTNER".equals(s(candidate,"candidateSource"))
                && roster.holdsPartner(game,player,n(candidate,"partnerId")))return "已持有该伙伴";
        if(("QUEST".equals(kind) || "TREASURE_QUEST".equals(s(candidate,"candidateSource"))) && candidate.containsKey("questId")
                && store.optional("SELECT id FROM player_quest WHERE game_id=? AND player_id=? AND quest_id=? AND status IN('IN_PROGRESS','READY_TO_SETTLE','READY_TO_SUBMIT')",game,player,n(candidate,"questId"))!=null)return "已经持有该任务";
        if("OPTIONAL".equals(kind) && "RELIC_BADGE".equals(source))return relics.badgeReason(game,player,candidate);
        if("OPTIONAL".equals(kind) && "TREASURE_CONTINUE".equals(source) && "KEEP".equals(s(candidate,"mode")) && n(store.player(game,player),"coins")<n(candidate,"payCoins"))return "金币不足，不能支付续留费用，请选择结束任务";
        if("TOKEN_CHOICE".equals(kind))return token.reason(game,candidate);
        if("THEFT_PENALTY".equals(kind))return theftPenalty.candidateReason(game,player,candidate);
        if("THEFT_SELECTION".equals(kind)){var t=theft.row(game,n(head,"source_id"));return theft.selectable(game,s(t,"target_type"),t.get("defender_player_id")==null?null:n(t,"defender_player_id")).stream().anyMatch(c->n(c,"cardId")==n(candidate,"cardId"))?null:"THEFT_TARGET_CHANGED";}
        if("CHARACTER_START".equals(kind))return characters.startChoiceReason(game,player);
        if("FORCED_ORGANIZE".equals(kind))return organization.targets(game,player).stream().anyMatch(c->n(c,"playerItemId")==n(candidate,"playerItemId") && n(c,"playerPartnerId")==n(candidate,"playerPartnerId") && Objects.toString(c.get("actionType"),"DISCARD_ITEM").equals(Objects.toString(candidate.get("actionType"),"DISCARD_ITEM")))?null:"整理实例已不在本人持有区";
        if("QUEST".equals(kind))return candidateCapacityReason(game,head,candidate);
        if(Set.of("TELESCOPE","STAFF_START","TRAILER_START","STORYBOOK_TRIGGER","QUEST").contains(kind))return itemChoices.reason(game,player,kind,candidate);
        if("FORCED_TARGET".equals(kind))return pendingEffects.forcedTargetValid(game,head,candidate)?null:"该强制目标当前不合法";
        if("PARTNER".equals(kind))partner=n(candidate,"partnerId");
        if(partner==null)return candidateCapacityReason(game,head,candidate);
        final long partnerId=partner;var p=store.player(game,player);
        if(roster.holdsPartner(game,player,partnerId))return "已持有该伙伴";
        if("THEFT_TRANSFER".equals(source) && !team.canReceive(game,player,partnerId,null))return "伙伴栏已满，请先按原费用整理，或放弃偷得的实卡";
        if(!team.canReceive(game,player,partnerId,null) && n(p,"current_social_points")<roster.dismissalCost(game,player))return "伙伴栏已满且替换所需社交点不足";
        if(!"PARTNER_RECRUIT".equals(source))return candidateCapacityReason(game,head,candidate);
        var options=recruitmentRules.recruitOptions(game,player,head,candidate,true,false);
        if(options.stream().anyMatch(o->Boolean.TRUE.equals(o.get("canExecute"))))return null;
        return options.stream().map(o->s(o,"unavailableReason")).filter(Objects::nonNull).findFirst().orElse("当前没有满足且可支付的招募条件");
    }
    public String candidateCapacityReason(long game,Map<String,Object> head,Map<String,Object> candidate) {
        long player=n(head,"player_id");String kind=s(head,"kind");
        if("THORAX_REPLACE".equals(s(head,"source_type")))
            return itemState.rosterChangeReason(game,player,n(candidate,"partnerId"),n(head,"source_id"),Set.of());
        if("ROCKHOOF_SWAP".equals(s(head,"source_type")))
            return itemState.exchangeReason(game,player,n(candidate,"payPlayerItemId"),n(candidate,"discardItemId"));
        if("PARTNER_QUEST_CHOICE".equals(s(head,"source_type"))){
            if("PARTNER".equals(s(candidate,"candidateSource")))return itemState.rosterChangeReason(game,player,n(candidate,"partnerId"),null,Set.of());
            if("TREASURE_QUEST".equals(s(candidate,"candidateSource")))kind="QUEST";
        }
        if("QUEST".equals(kind) && com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestReviewService.slotFree(
                store.admitted(game,com.ariaplume.es.game.engine.resource.ResourceKind.QUEST,n(candidate,"questId"))))return null;
        if("QUEST".equals(kind) && "PAPER_PEN".equals(s(head,"source_type")) && itemChoices.reason(game,player,kind,candidate)!=null)return "纸笔任务栏已满，仅可放弃这张待领取任务";
        if("QUEST".equals(kind))return itemChoices.reason(game,player,kind,candidate);
        if("PARTNER".equals(kind))return "PARTNER_RECRUIT".equals(s(head,"source_type"))?recruitmentRules.candidateCapacityReason(game,player,n(candidate,"partnerId")):itemState.rosterChangeReason(game,player,n(candidate,"partnerId"),null,Set.of());
        if("ITEM".equals(kind))return itemState.receiveReason(game,player,n(candidate,"itemId"));
        return inventory.unavailable(game,player,kind);
    }
}
