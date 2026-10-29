package com.ariaplume.es.game.engine.reward;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.history.service.GameOperationEventScope;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineRewards {
    public static final Set<String> ORGANIZE_ACTIONS=Set.of("EQUIP_ITEM","UNEQUIP_ITEM","DISCARD_ITEM","ABANDON_QUEST");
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
        return store.insert("INSERT INTO game_pending_reward(game_id,player_id,queue_seq,kind,source_type,source_id,status,candidates_json,source_operation_id) VALUES(?,?,?,?,?,?,'PENDING',?,?)",
                gameId,playerId,seq,kind,source,sourceId,json(candidates),GameOperationEventScope.current().operationId());
    }
    public long itemChoice(long gameId,long playerId,int count,String source,Long sourceId) {
        var cards=decks.drawItems(gameId,count);var candidates=new ArrayList<Map<String,Object>>();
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
        var deck=new ArrayList<>(store.rows("SELECT * FROM game_investigation_card WHERE game_id=? AND card_status='DECK' ORDER BY id",gameId));Collections.shuffle(deck,new java.security.SecureRandom());
        var candidates=new ArrayList<Map<String,Object>>();
        for(var card:deck.subList(0,Math.min(count,deck.size()))) {
            var config=store.admitted(gameId,ResourceKind.TREASURE,n(card,"investigation_card_id"));
            ResourceKind target=ResourceKind.valueOf(s(config,"target_type"));store.admitted(gameId,target,n(config,"target_id"));
            store.changed("UPDATE game_investigation_card SET card_status='DRAWN',owner_player_id=? WHERE id=? AND game_id=? AND card_status='DECK'",playerId,n(card,"id"),gameId);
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

    public void resolve(long gameId,long playerId,Map<String,Object> payload) {
        var head=head(gameId);
        if(head==null || n(head,"player_id")!=playerId || number(payload,"rewardId")!=n(head,"id"))throw new BusinessException(ErrorCode.GAME_REWARD_NOT_HEAD);
        boolean abandon=Boolean.TRUE.equals(payload.get("abandon"));
        var candidates=objects(head.get("candidates_json"));String kind=s(head,"kind");
        if(abandon && !canAbandon(kind))throw new BusinessException(ErrorCode.GAME_REWARD_ABANDON_FORBIDDEN);
        long chosen=abandon ? -1 : number(payload,"cardId");
        var card=candidates.stream().filter(c->n(c,"cardId")==chosen).findFirst().orElse(null);
        if(!abandon && card==null)throw new BusinessException(ErrorCode.PARAM_INVALID,"选择不属于队首候选");
        if(!abandon && "FORCED_TARGET".equals(kind) && !forcedTargetValid(gameId,head,card))throw new BusinessException(ErrorCode.GAME_REWARD_TARGET_INVALID);
        if(!abandon) switch(kind) {
            case "ITEM" -> acquireItem(gameId,playerId,chosen,n(card,"itemId"),"PENDING",s(head,"source_type"));
            case "PARTNER" -> acquirePartner(gameId,playerId,card,payload,s(head,"source_type"));
            case "TREASURE" -> acquireTreasure(gameId,playerId,card,payload);
            case "OPTIONAL","FORCED_TARGET" -> applyPayload(gameId,"FORCED_TARGET".equals(kind)?n(card,"targetPlayerId"):playerId,object(card.get("effectPayload")),s(head,"source_type"),n(head,"source_id"));
            default -> throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"待办类型尚未开放："+kind);
        }
        for(var candidate:candidates) {
            if(!abandon && n(candidate,"cardId")==chosen)continue;
            if(kind.equals("ITEM")) store.changed("UPDATE game_item_card SET card_status='DECK',owner_player_id=NULL WHERE id=? AND game_id=? AND card_status='PENDING'",n(candidate,"cardId"),gameId);
            if(kind.equals("PARTNER")) store.changed("UPDATE game_partner_card SET card_status='DECK',owner_player_id=NULL,offer_id=NULL,offer_slot_no=NULL WHERE id=? AND game_id=? AND card_status='OFFER'",n(candidate,"cardId"),gameId);
            if(kind.equals("TREASURE"))store.changed("UPDATE game_investigation_card SET card_status='DECK',owner_player_id=NULL WHERE id=? AND game_id=? AND card_status='DRAWN' AND owner_player_id=?",n(candidate,"cardId"),gameId,playerId);
            if(Set.of("ITEM","PARTNER","TREASURE").contains(kind))facts.event(gameId,playerId,"REWARD_CANDIDATE_RETURNED",kind+"_CARD",n(candidate,"cardId"),kind,null,"SUCCESS","CARD_STATUS",null,Map.of("rewardId",n(head,"id"),"source",s(head,"source_type")));
        }
        if(kind.equals("PARTNER") && head.get("source_id")!=null)
            store.changed("UPDATE player_partner_offer SET status=? WHERE id=? AND game_id=? AND status='OPEN'",abandon?"RETURNED":"RESOLVED",n(head,"source_id"),gameId);
        store.changed("UPDATE game_pending_reward SET status=?,unavailable_reason=NULL WHERE id=? AND game_id=? AND status='PENDING'",abandon?"ABANDONED":"CLAIMED",n(head,"id"),gameId);
        facts.event(gameId,playerId,abandon?"REWARD_ABANDONED":"REWARD_CLAIMED","REWARD",n(head,"id"),kind,chosen<0?null:chosen,"SUCCESS","REWARD_STATUS",null,Map.of("source",s(head,"source_type")));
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
        if(!store.rows("SELECT id FROM player_partner WHERE game_id=? AND player_id=? AND partner_id=? AND status IN('ACTIVE','PENDING_ACTIVE')",game,player,partnerId).isEmpty())return "已持有该伙伴";
        if(partnerCount(game,player)>=3 && n(p,"current_social_points")<2)return "伙伴栏已满且替换所需社交点不足";
        if(!"PARTNER_RECRUIT".equals(source))return null;
        for(var rule:store.configs(game,ResourceKind.PARTNER_RECRUIT,true)) {
            if(n(rule,"partner_id")!=partnerId || n(rule,"enabled")!=1)continue;
            if(Boolean.FALSE.equals(rule.get("runtime_enabled")))continue;
            if(!Set.of("DEFAULT_PRESTIGE","COINS_SPEND","LOWEST_EQUIV_PRESTIGE").contains(s(rule,"condition_type")))throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED);
            if(n(p,"prestige")<n(rule,"cost_prestige") || n(p,"coins")<n(rule,"cost_coins"))continue;
            if("LOWEST_EQUIV_PRESTIGE".equals(s(rule,"condition_type"))) {
                int own=equivalentPrestige(game,player);boolean lowest=true;
                for(var other:store.rows("SELECT id FROM game_player WHERE game_id=?",game))if(equivalentPrestige(game,n(other,"id"))<own){lowest=false;break;}
                if(!lowest)continue;
            }
            return null;
        }
        return "当前没有满足且可支付的招募条件";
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
        store.changed("UPDATE game_investigation_card SET card_status='RESOLVED' WHERE id=? AND game_id=? AND owner_player_id=? AND card_status='DRAWN'",n(card,"cardId"),gameId,playerId);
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
        store.changed("UPDATE game_item_card SET card_status='HAND',owner_player_id=?,player_item_id=?,shop_shelf_id=NULL WHERE id=? AND game_id=? AND card_status=?",playerId,instance,cardId,gameId,before);
        facts.event(gameId,playerId,"ITEM_ACQUIRED","PLAYER_ITEM",instance,"ITEM",itemId,"SUCCESS","ITEM",1,
                Map.of("source",source,"playerItemId",instance,"gameItemCardId",cardId,"fromStatus",before,"toStatus","HAND"));
        return instance;
    }
    private void acquirePartner(long gameId,long playerId,Map<String,Object> card,Map<String,Object> payload,String source) {
        long partnerId=n(card,"partnerId");var partner=store.admitted(gameId,ResourceKind.PARTNER,partnerId);
        if(!store.rows("SELECT id FROM player_partner WHERE game_id=? AND player_id=? AND partner_id=? AND status IN('ACTIVE','PENDING_ACTIVE')",gameId,playerId,partnerId).isEmpty())throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"已持有该伙伴");
        if(partnerCount(gameId,playerId)>=3) {
            long dismissed=number(payload,"dismissPlayerPartnerId");
            var owned=store.one("SELECT * FROM player_partner WHERE game_id=? AND player_id=? AND id=? AND status IN('ACTIVE','PENDING_ACTIVE')",gameId,playerId,dismissed);
            facts.resource(gameId,playerId,"SOCIAL",-2,"RECRUIT_REPLACEMENT",Map.of("playerPartnerId",dismissed));
            store.changed("UPDATE player_partner SET status='DISMISSED' WHERE id=? AND player_id=? AND game_id=?",dismissed,playerId,gameId);
            if(owned.get("partner_card_id")!=null)store.changed("UPDATE game_partner_card SET card_status='DECK',owner_player_id=NULL,player_partner_id=NULL WHERE game_id=? AND id=?",gameId,n(owned,"partner_card_id"));
            facts.event(gameId,playerId,"PARTNER_DISMISSED","PLAYER_PARTNER",dismissed,"PARTNER",n(owned,"partner_id"),"SUCCESS","PARTNER_STATUS",-1,Map.of("source","RECRUIT_REPLACEMENT"));
        }
        if(source.equals("PARTNER_RECRUIT")) payRecruit(gameId,playerId,partnerId,payload);
        long effective=n(store.clock(gameId,playerId),"personal_turn_no")+1;
        boolean investigation=source.equals("INVESTIGATION");
        long instance=store.insert("INSERT INTO player_partner(game_id,player_id,partner_id,partner_card_id,status,effective_turn_seq) VALUES(?,?,?,?,'PENDING_ACTIVE',NULL)",gameId,playerId,partnerId,investigation?null:n(card,"cardId"));
        store.changed("INSERT INTO game_partner_activation(player_partner_id,game_id,player_id,effective_personal_turn) VALUES(?,?,?,?)",instance,gameId,playerId,effective);
        if(!investigation)store.changed("UPDATE game_partner_card SET card_status='PLAYER',owner_player_id=?,player_partner_id=?,offer_id=NULL,offer_slot_no=NULL WHERE id=? AND game_id=? AND card_status='OFFER'",playerId,instance,n(card,"cardId"),gameId);
        facts.event(gameId,playerId,"PARTNER_RECRUITED","PLAYER_PARTNER",instance,"PARTNER",partnerId,"SUCCESS","PARTNER_STATUS",1,
                Map.of("source",source,investigation?"gameInvestigationCardId":"gamePartnerCardId",n(card,"cardId"),"partnerCode",s(partner,"partner_code"),"effectivePersonalTurn",effective));
    }
    private void payRecruit(long gameId,long playerId,long partnerId,Map<String,Object> payload) {
        var options=store.configs(gameId,ResourceKind.PARTNER_RECRUIT,true).stream().filter(c->n(c,"partner_id")==partnerId && n(c,"enabled")==1).sorted(Comparator.comparingLong(c->n(c,"sort_order"))).toList();
        int index=payload.get("conditionIndex")==null?1:((Number)payload.get("conditionIndex")).intValue();
        if(index<1 || index>options.size())throw new BusinessException(ErrorCode.PARAM_INVALID,"招募条件编号无效");
        var rule=options.get(index-1);
        if(Boolean.FALSE.equals(rule.get("runtime_enabled")))throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"该招募替代条件的道具依赖尚未开放");
        if("LOWEST_EQUIV_PRESTIGE".equals(s(rule,"condition_type"))) {
            int own=equivalentPrestige(gameId,playerId);
            for(var p:store.rows("SELECT id FROM game_player WHERE game_id=?",gameId))if(equivalentPrestige(gameId,n(p,"id"))<own)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"折合声望不是最低");
        } else if(!Set.of("DEFAULT_PRESTIGE","COINS_SPEND").contains(s(rule,"condition_type")))throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED);
        facts.resource(gameId,playerId,"PRESTIGE",-(int)n(rule,"cost_prestige"),"PARTNER_RECRUIT",Map.of("partnerId",partnerId));
        facts.resource(gameId,playerId,"COINS",-(int)n(rule,"cost_coins"),"PARTNER_RECRUIT",Map.of("partnerId",partnerId));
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
}
