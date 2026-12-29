package com.ariaplume.es.game.engine.action;
import com.ariaplume.es.game.engine.pending.PendingPolicy;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.partner.vo.PartnerDismissalAvailabilityVO;
import com.ariaplume.es.partner.vo.PartnerDismissalResultVO;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

import com.ariaplume.es.game.engine.pending.*;
import com.ariaplume.es.game.engine.pending.PendingPolicy.Block;
@Service
public class PartnerRosterService {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.ReviewRuntime modules;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.economy.EconomyReviewService economy;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.boss.BossReviewService boss;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.skill.SkillDispatcher skills;
    @org.springframework.beans.factory.annotation.Autowired private PendingQueue queue;
    @org.springframework.beans.factory.annotation.Autowired private EngineItemState itemState;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineDecks decks;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineStore store;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineFacts facts;








    public boolean holdsPartner(long game,long player,long partner) {
        return store.optional("SELECT id FROM player_partner WHERE game_id=? AND player_id=? AND partner_id=? AND status IN('ACTIVE','PENDING_ACTIVE') LIMIT 1",game,player,partner)!=null;
    }
    public long join(long game,long player,Map<String,Object> card,String source){
        long id=n(card,"partnerId");var config=store.admitted(game,ResourceKind.PARTNER,id);
        if(holdsPartner(game,player,id))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"已持有该伙伴");
        String reason=itemState.rosterChangeReason(game,player,id,null,Set.of());if(reason!=null)throw new BusinessException(ErrorCode.GAME_REWARD_CAPACITY,reason);
        long effective=n(store.clock(game,player),"personal_turn_no")+1;
        long instance=store.insert("INSERT INTO player_partner(game_id,player_id,partner_id,partner_card_id,status,effective_turn_seq) VALUES(?,?,?,?,'PENDING_ACTIVE',NULL)",game,player,id,n(card,"cardId"));
        store.changed("INSERT INTO game_partner_activation(player_partner_id,game_id,player_id,effective_personal_turn) VALUES(?,?,?,?)",instance,game,player,effective);
        var bind=new LinkedHashMap<String,Object>();bind.put("owner_player_id",player);bind.put("player_partner_id",instance);bind.put("offer_id",null);bind.put("offer_slot_no",null);
        decks.lifecycle().transition(game,DeckKind.PARTNER,n(card,"cardId"),"THEFT_TRANSFER".equals(source)?"PENDING":"OFFER","PLAYER",bind);
        boolean acquired=Set.of("THEFT_TRANSFER","REVIEW_PARTNER_GRANT").contains(source);
        var details=new LinkedHashMap<String,Object>(Map.of("source",source,"gamePartnerCardId",n(card,"cardId"),"partnerCode",s(config,"partner_code"),"effectivePersonalTurn",effective));
        if(card.get("grantSource") instanceof String grant)details.put("grantSource",grant);
        facts.event(game,player,acquired?"PARTNER_ACQUIRED":"PARTNER_RECRUITED","PLAYER_PARTNER",instance,"PARTNER",id,"SUCCESS","PARTNER_STATUS",1,details);
        return instance;
    }
    public void detachForTheft(long game,long player,long instance,long recipient){
        var owned=store.one("SELECT p.* FROM player_partner p JOIN game_partner_card c ON c.id=p.partner_card_id AND c.game_id=p.game_id AND c.player_partner_id=p.id AND c.owner_player_id=p.player_id AND c.partner_id=p.partner_id AND c.card_status='PLAYER' WHERE p.game_id=? AND p.player_id=? AND p.id=? AND p.status IN('ACTIVE','PENDING_ACTIVE')",game,player,instance);
        store.changed("UPDATE player_partner SET status='STOLEN' WHERE id=? AND game_id=? AND player_id=? AND status IN('ACTIVE','PENDING_ACTIVE')",instance,game,player);
        var bind=new LinkedHashMap<String,Object>();bind.put("owner_player_id",recipient);bind.put("player_partner_id",null);bind.put("offer_id",null);bind.put("offer_slot_no",null);decks.lifecycle().transition(game,DeckKind.PARTNER,n(owned,"partner_card_id"),"PLAYER","PENDING",bind);
    }

    public Block dismissalTiming(Map<String,Object> state,Map<String,Object> head,long player,boolean running,boolean pending) {
        return PendingPolicy.dismissal(state,head,player,running,pending);
    }
    public int dismissalCost(long game,long player) {
        return economy.dismissal(game,player).social();
    }
    private Block restriction(long game,long player,Long instance) {
        if(instance!=null && boss.partnerInstanceDisabled(game,player,instance))return new Block("PARTNER_DISABLED","伙伴被禁用，当前不能遣散",ErrorCode.ACTION_NOT_AVAILABLE);
        String reason=skills.actionReason(game,player,"DISMISS_PARTNER",instance==null?Map.of():Map.of("playerPartnerId",instance));
        return reason==null?null:new Block("PARTNER_SKILL_RESTRICTION",reason,ErrorCode.ACTION_NOT_AVAILABLE);
    }
    public PartnerDismissalAvailabilityVO dismissalAvailability(long game,long player,Long instance,Block timing) {
        Block block=timing;
        String moduleBlock=modules.actionBlock(game,player,"DISMISS_PARTNER");
        if(block==null && moduleBlock!=null)block=new Block("MODULE_BLOCKED",moduleBlock,ErrorCode.ACTION_NOT_AVAILABLE);
        if(block==null && modules.foreignCheck(game,player))block=new Block("COORDINATED_CHECK_PENDING","等待成组判定结束",ErrorCode.CHECK_ROLL_PENDING);
        var held=store.rows("SELECT id FROM player_partner WHERE game_id=? AND player_id=? AND status IN('ACTIVE','PENDING_ACTIVE') ORDER BY id",game,player).stream().filter(p->instance==null?!boss.partnerInstanceDisabled(game,player,n(p,"id")):n(p,"id")==instance).toList();
        if(block==null && held.isEmpty())block=new Block("NO_PARTNER_TO_DISMISS","没有可遣散的伙伴实例",ErrorCode.ACTION_NOT_AVAILABLE);
        int cost=dismissalCost(game,player);
        if(block==null)block=restriction(game,player,instance);
        if(block==null && n(store.player(game,player),"current_social_points")<cost)block=new Block("INSUFFICIENT_SOCIAL","遣散伙伴需要"+cost+"社交点",ErrorCode.RESOURCE_NOT_ENOUGH);
        if(block==null && held.stream().noneMatch(p->itemState.rosterChangeReason(game,player,null,n(p,"id"),Set.of())==null))block=new Block("ROSTER_CHANGE_CAPACITY","遣散后会超员或超载，请先整理",ErrorCode.GAME_REWARD_CAPACITY);
        return new PartnerDismissalAvailabilityVO(block==null,block==null?null:block.code(),block==null?null:block.text(),cost);
    }
    public PartnerDismissalResultVO dismiss(long game,long player,long instance) {
        var owned=dismissiblePartner(game,player,instance);
        var availability=dismissalAvailability(game,player,instance,null);
        if(!availability.canExecute())throw new BusinessException(switch(availability.unavailableReasonCode()){
            case "ROSTER_CHANGE_CAPACITY"->ErrorCode.GAME_REWARD_CAPACITY;
            case "INSUFFICIENT_SOCIAL"->ErrorCode.RESOURCE_NOT_ENOUGH;
            default->ErrorCode.ACTION_NOT_AVAILABLE;
        },availability.unavailableReason());
        int paid=dismissOwned(game,player,owned,"PLAYER_DISMISSAL");
        return new PartnerDismissalResultVO(instance,n(owned,"partner_id"),"DISMISSED",paid,
                (int)n(store.player(game,player),"current_social_points"));
    }
    public void dismissForReplacement(long game,long player,long instance){
        var block=restriction(game,player,instance);
        if(block!=null)throw block.exception();
        dismissOwned(game,player,dismissiblePartner(game,player,instance),"RECRUIT_REPLACEMENT");
    }
    public void dismissForSkill(long game,long player,long instance,String source){
        var block=restriction(game,player,instance);
        if(block!=null)throw block.exception();
        leave(game,player,dismissiblePartner(game,player,instance),source);
    }
    public void forceDismiss(long game,long player,long instance){
        var head=queue.head(game);
        if(head==null || n(head,"player_id")!=player || !"FORCED_ORGANIZE".equals(s(head,"kind")))throw new BusinessException(ErrorCode.GAME_REWARD_NOT_HEAD);
        leave(game,player,dismissiblePartner(game,player,instance),"FORCED_ORGANIZATION");
    }
    private Map<String,Object> dismissiblePartner(long game,long player,long instance) {
        var owned=store.optional("SELECT * FROM player_partner WHERE game_id=? AND player_id=? AND id=? AND status IN('ACTIVE','PENDING_ACTIVE')",game,player,instance);
        if(owned==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"该伙伴实例不属于你，或已离队");
        return owned;
    }
    private int dismissOwned(long game,long player,Map<String,Object> owned,String source) {
        long instance=n(owned,"id");
        var quote=economy.dismissal(game,player);
        facts.resource(game,player,"SOCIAL",-quote.social(),source,Map.of("playerPartnerId",instance));
        leave(game,player,owned,source);
        economy.afterDismissal(game,player,quote,instance);
        return quote.social();
    }
    private void leave(long game,long player,Map<String,Object> owned,String source){
        long instance=n(owned,"id");
        store.changed("UPDATE player_partner SET status='DISMISSED' WHERE id=? AND player_id=? AND game_id=? AND status IN('ACTIVE','PENDING_ACTIVE')",instance,player,game);
        if(owned.get("partner_card_id")!=null)decks.lifecycle().discard(game,DeckKind.PARTNER,n(owned,"partner_card_id"),"PLAYER",player,source,Map.of("playerPartnerId",instance));
        facts.event(game,player,"PARTNER_DISMISSED","PLAYER_PARTNER",instance,"PARTNER",n(owned,"partner_id"),"SUCCESS","PARTNER_STATUS",-1,Map.of("source",source));
    }


    public int equivalentPrestige(long gameId,long playerId) {
        int value=(int)n(store.player(gameId,playerId),"prestige");
        var rules=store.configs(gameId,ResourceKind.PARTNER_RECRUIT,false);
        for(var owned:store.rows("SELECT partner_id FROM player_partner WHERE game_id=? AND player_id=? AND status IN('ACTIVE','PENDING_ACTIVE')",gameId,playerId)) {
            long partner=n(owned,"partner_id");
            if("INVESTIGATION".equals(s(store.admitted(gameId,ResourceKind.PARTNER,partner),"source_deck"))){
                value=Math.addExact(value,4);
                continue;
            }
            var cost=rules.stream().filter(c->n(c,"partner_id")==partner && "DEFAULT_PRESTIGE".equals(s(c,"condition_type"))).findFirst()
                    .orElseThrow(()->new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"伙伴基础招募声望缺失"));
            value=Math.addExact(value,Math.toIntExact(n(cost,"cost_prestige")));
        }
        // 调查伙伴只跟随现持有人，已结算的调查记录不再代表持有。
        for(var card:store.rows("SELECT investigation_card_id FROM game_investigation_card WHERE game_id=? AND owner_player_id=? AND card_status='RESOLVED'",gameId,playerId)){
            var config=store.config(gameId,ResourceKind.TREASURE,n(card,"investigation_card_id"));
            if(!"PARTNER".equals(s(config,"target_type")))value=Math.addExact(value,4);
        }
        return value;
    }
}
