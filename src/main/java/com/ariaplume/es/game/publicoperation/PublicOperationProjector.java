package com.ariaplume.es.game.publicoperation;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import org.springframework.stereotype.Component;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 不能序列化完整玩家视图或原请求。每层对象单独选择公开字段。
@Component
public class PublicOperationProjector {
    private final EngineStore store;
    public PublicOperationProjector(EngineStore store){this.store=store;}
    private String currentRead(){return org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive() && !org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly()?" FOR UPDATE":"";}
    private Map<String,Object> current(String sql,Object... args){return store.optional(sql+currentRead(),args);}
    public static Map<String,Object> pick(Map<String,Object> source,String... keys){
        var out=new LinkedHashMap<String,Object>();for(String k:keys)if(source.containsKey(k))out.put(k,source.get(k));return out;
    }
    public Map<String,Object> face(long game,ResourceKind kind,long id){
        var c=store.admitted(game,kind,id);
        if(kind==ResourceKind.CHARACTER)return pick(c,"id","code","name","skill_name","skill_effect_id");
        if(kind==ResourceKind.ITEM)return pick(c,"id","item_name","description","item_type","item_category","buy_price","sell_price","attr_strength_delta","attr_speed_delta","attr_social_delta","attr_charm_delta","attr_magic_delta","attr_mind_delta");
        if(kind==ResourceKind.QUEST)return pick(c,"id","quest_code","quest_name","description","reward_text","location_text");
        var card=pick(c,"id","partner_code","partner_name","name","description","background","attr_strength","attr_speed","attr_social","attr_charm","attr_magic","attr_mind","recruit_condition","skill_one","skill_two","bond_skill");
        card.put("attributes",store.configs(game,ResourceKind.PARTNER_ATTRIBUTE,true).stream().filter(a->n(a,"partner_id")==id).map(a->pick(a,"attribute_type","attribute_value","attr_strength","attr_speed","attr_social","attr_charm","attr_magic","attr_mind")).toList());
        card.put("skills",store.configs(game,ResourceKind.PARTNER_SKILL,true).stream().filter(a->n(a,"partner_id")==id).map(a->pick(a,"skill_name","description","skill_text","effect_id")).toList());return card;
    }
    public Map<String,Object> candidate(long game,String kind,Map<String,Object> c){
        var out=pick(c,"cardId","itemId","partnerId","targetPlayerId","offerId","candidateSource","tokenReservationId");
        if("ITEM".equals(kind))out.put("face",face(game,ResourceKind.ITEM,n(c,"itemId")));
        if("PARTNER".equals(kind))out.put("face",face(game,ResourceKind.PARTNER,n(c,"partnerId")));
        if("OPTIONAL".equals(kind)){
            if("PARTNER".equals(s(c,"candidateSource")) && c.containsKey("partnerId"))
                out.put("face",face(game,ResourceKind.PARTNER,n(c,"partnerId")));
            if("PRESTIGE".equals(s(c,"candidateSource")))out.put("prestige",n(c,"prestige"));
        }
        return out;
    }
    public Map<String,Object> skill(long game,long actor,Map<String,Object> skill){
        var out=pick(skill,"skill_effect_id","skill_name","skill_text");String effect=s(skill,"skill_effect_id");
        if("PARTNER".equals(s(skill,"sourceType"))){long partner=n(skill,"sourceId");out.put("sourceType","PARTNER");out.put("sourceId",partner);out.put("card",pick(store.admitted(game,ResourceKind.PARTNER,partner),"id","partner_code","partner_name","name"));return out;}
        var character=store.admitted(game,ResourceKind.CHARACTER,n(store.player(game,actor),"initial_character_id"));
        if(Objects.equals(effect,s(character,"skill_effect_id"))){out.put("sourceType","CHARACTER");out.put("sourceId",n(character,"id"));out.put("card",face(game,ResourceKind.CHARACTER,n(character,"id")));}
        else for(var source:store.configs(game,ResourceKind.PARTNER_SKILL,true))if(Objects.equals(effect,s(source,"effect_id"))){out.put("sourceType","PARTNER");out.put("sourceId",n(source,"partner_id"));out.put("card",pick(store.admitted(game,ResourceKind.PARTNER,n(source,"partner_id")),"id","partner_code","partner_name","name"));break;}
        return out;
    }
    public String skillName(Map<String,Object> skill){
        String name=s(skill,"skill_name");if(name!=null && !name.isBlank())return name;
        // 旧副本只有带标题的牌面文字；这里只提取展示标题，不据此判断技能或数值。
        String text=s(skill,"skill_text");if(text!=null && !text.isBlank()){if(text.startsWith("“") && text.indexOf('”',1)>1)return text.substring(1,text.indexOf('”',1));int colon=text.indexOf('：');return colon>0?text.substring(0,colon):text;}
        throw new IllegalStateException("已生效技能缺少本局展示名称");
    }
    public Map<String,Object> check(long game,long id){
        var c=current("SELECT * FROM pending_game_check WHERE game_id=? AND id=?",game,id);if(c==null)return Map.of();
        var out=new LinkedHashMap<String,Object>();
        out.putAll(pick(c,"business_type","attribute_type","attribute_value","modifier","difficulty","social_cost","status","authorization_round","effective_dice","success","final_value","fallback_used"));
        out.put("success",c.get("success")==null?null:n(c,"success")==1);out.put("fallback_used",n(c,"fallback_used")==1);
        out.put("checkId",id);out.put("cellId",c.get("quest_point_cell_id"));out.put("expiresAt",c.get("expires_at")==null?null:time(c.get("expires_at")).toString());
        if(c.get("player_quest_id")!=null)out.put("playerQuestId",n(c,"player_quest_id"));
        if(c.get("quest_id")!=null)out.put("questId",n(c,"quest_id"));
        if("FOREST_MOVE".equals(s(c,"business_type")))out.put("attribute_type",null);
        if(c.get("preparation_json")!=null){Map<String,Object> p;
            try{p=object(c.get("preparation_json"));if(p==null)p=Map.of();}
            catch(RuntimeException malformed){if(!"CANCELLED".equals(s(c,"status")))throw malformed;p=Map.of();out.put("preparationUnavailable",true);}
            out.put("diceProtocol",p.get("diceProtocol"));
            if(p.get("serverDice") instanceof Map<?,?> d){var dice=object(d);out.put("diceState",dice.get("phase"));
                if(dice.get("current") instanceof Map<?,?> point)out.put("currentRoll",pick(object(point),"authorizationRound","effectiveDice","fixedEffectSource","generatedAt","origin","skillBonus","skillEffectSource","directionDice","finalValuePreview"));}
            if("FOREST_MOVE".equals(s(c,"business_type")))out.put("direction",pick(p,"fromCellId","requestedTargetCellId","directionIndex","costSpeed","costCoins"));
        }
        if(c.get("quest_id")!=null && !"CANCELLED".equals(s(c,"status")))out.put("questFace",face(game,ResourceKind.QUEST,n(c,"quest_id")));return out;
    }

    public Map<String,Object> reward(long game,long id){
        var row=current("SELECT * FROM game_pending_reward WHERE game_id=? AND id=? AND status='PENDING'",game,id);if(row==null)return null;
        var out=new LinkedHashMap<String,Object>();out.put("rewardId",id);out.put("ownerPlayerId",n(row,"player_id"));out.put("queueSeq",n(row,"queue_seq"));out.put("kind",s(row,"kind"));out.put("sourceType",s(row,"source_type"));out.put("sourceId",row.get("source_id"));out.put("claimCount",1);
        if(row.get("draw_summary_json")!=null)out.put("drawResult",pick(object(row.get("draw_summary_json")),"deckType","source","requestedCount","actualCount","shortage","shortageCode","message"));
        out.put("candidates",objects(row.get("candidates_json")).stream().map(c->candidate(game,s(row,"kind"),c)).toList());return out;
    }
    public Map<String,Object> payment(Object value){
        var p=object(json(value));var out=pick(p,"method","conditionIndex","playerItemId");
        if(p.get("cost") instanceof Map<?,?> cost)out.put("cost",pick(object(cost),"coins","prestige","social","itemQuantity"));return out;
    }
    public Map<String,Object> result(Object receipt){
        var r=object(json(receipt));var out=new LinkedHashMap<String,Object>();
        out.putAll(pick(r,"actionType","partnerOfferId","socialSpent","cancellationReason"));
        if(r.get("skill") instanceof Map<?,?> skill)out.put("skill",pick(object(skill),"skill_effect_id","skill_name"));
        for(String field:List.of("checkResult","workResult","work","movement","questSettlement","partnerDismissal","partnerRecruit"))if(r.get(field) instanceof Map<?,?> nested){
            var source=object(nested);
            var value=pick(source,"dice","attributeType","attributeValue","modifier","difficulty","finalValue","success","rewardCoins","socialCost","movementOutcome","stayReason","requestedTargetCellId","actualTargetCellId","fromCellId","fromCellCode","fromCellName","requestedTargetCellCode","requestedTargetCellName","actualTargetCellCode","actualTargetCellName","costSpeed","costCoins","playerQuestId","questId","coinsGranted","prestigeGranted","partnerBonusCoins","pendingItemRewardCount","playerPartnerId","partnerId","partnerName","status","recruited","dismissedPlayerPartnerId");
            if(source.get("payment") instanceof Map<?,?> payment){var pay=object(payment);var safe=pick(pay,"method","conditionIndex","playerItemId");if(pay.get("cost") instanceof Map<?,?> cost)safe.put("cost",pick(object(cost),"coins","prestige","social","itemQuantity"));value.put("payment",safe);}
            out.put(field,value);
        }
        if(r.get("pendingRewardsCreated") instanceof List<?> rewards)out.put("pendingRewardsCreated",rewards.stream().map(x->pick(object(x),"rewardId","kind","sourceType","sourceId","claimCount")).toList());
        if(r.get("deckDraws") instanceof List<?> draws)out.put("deckDraws",publicDraws(draws));
        if(r.get("questUpdates") instanceof List<?> updates)out.put("questUpdates",updates.stream().map(x->{
            var q=object(x);var v=pick(q,"playerQuestId","questId","questName","progress","targetCount","status","statusText","rewardCoins","rewardPrestige","rewardItemCount","objectivesStatus");
            if(q.get("objectives") instanceof List<?> goals)v.put("objectives",goals.stream().map(g->pick(object(g),"objectiveKey","text","completed","currentValue","requiredValue","unit","successful","stateAvailable")).toList());
            if(q.get("conditions") instanceof List<?> conditions)v.put("conditions",conditions.stream().map(g->pick(object(g),"conditionKey","text","satisfied","stateAvailable")).toList());
            return v;
        }).toList());

        var gains=new ArrayList<Map<String,Object>>();
        if(out.get("workResult") instanceof Map<?,?> work && n(object(work),"rewardCoins")>0)gains.add(Map.of("type","COINS","quantity",n(object(work),"rewardCoins"),"source","WORK"));
        if(out.get("questSettlement") instanceof Map<?,?> reward){
            var q=object(reward);if(n(q,"coinsGranted")>0)gains.add(Map.of("type","COINS","quantity",n(q,"coinsGranted"),"source","QUEST_SETTLEMENT","partnerBonusCoins",n(q,"partnerBonusCoins")));
            if(n(q,"prestigeGranted")>0)gains.add(Map.of("type","PRESTIGE","quantity",n(q,"prestigeGranted"),"source","QUEST_SETTLEMENT"));
            // 只追加绑定本任务的实际转入；系统奖励已含冻结加成，不再累加。
            if(r.get("rewardSettlement") instanceof Map<?,?> display && display.get("postings") instanceof List<?> lines)
                for(var raw:lines){
                    var line=object(raw);
                    if("TRANSFER".equals(s(line,"category")) && n(line,"playerQuestId")==n(q,"playerQuestId") && n(line,"delta")>0)
                        gains.add(pickTransfer(line));
                }
        }
        out.put("actualGains",gains);return out;
    }
    private Map<String,Object> pickTransfer(Map<String,Object> line){
        return Map.of("type",s(line,"resource"),"quantity",n(line,"delta"),"source",s(line,"source"),"playerQuestId",n(line,"playerQuestId"));
    }
    public List<Map<String,Object>> publicDraws(List<?> draws){return draws.stream().map(x->{
        var draw=pick(object(json(x)),"deckType","source","requestedCount","actualCount","shortage","shortageCode","message");
        // 历史回执内部批号可能包含requestId；公共批号独立生成并随记录持久化。
        draw.put("drawBatchId",UUID.randomUUID().toString());return draw;
    }).toList();}
}
