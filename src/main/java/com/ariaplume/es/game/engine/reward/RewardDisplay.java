package com.ariaplume.es.game.engine.reward;

import com.ariaplume.es.game.engine.EngineStore;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

/** 仅属于原操作作用域。计划解释来源，实际金额只统计已落账事实，不相加。 */
public final class RewardDisplay {
    private static final Set<String> TRANSFERS=Set.of("QUEST_JOURNEY_PHOTO","THEFT_TRANSFER","QUEST_DUEL",
            "SHADOW_DUEL","SOMBRA_SHARE","SOMBRA_DEFEAT");
    private static final Set<String> EXTRAS=Set.of("PARTNER_QUEST_REWARD","QUEST_SOLO_BONUS","QUEST_CONTEST_BASIC",
            "PARTNER_QUEST_CHOICE","CHRYSALIS_INFILTRATION","SOMBRA_TAX");
    private static final class Receipt {
        final List<Map<String,Object>> postings=new ArrayList<>(),plans=new ArrayList<>(),cards=new ArrayList<>();
        final List<Map<String,Object>> specialRewards=new ArrayList<>();
        Long quest, reward;
    }
    private final Map<Long,Receipt> receipts=new HashMap<>();
    private Receipt receipt(long player){return receipts.computeIfAbsent(player,k->new Receipt());}
    private static Map<String,Object> fields(Map<String,Object> row,String... keys){
        var out=new LinkedHashMap<String,Object>();
        for(String key:keys)if(row.get(key)!=null)out.put(key,row.get(key));
        return out;
    }
    public void resolved(long player,Map<String,Object> head){
        var r=receipt(player);
        r.reward=n(head,"id");
        // 同一来源还可派发调查任务，此时 source_id 是实卡而非任务实例。
        if("PARTNER_QUEST_CHOICE".equals(s(head,"source_type")) && objects(head.get("candidates_json")).stream()
                .anyMatch(c->"PRESTIGE".equals(s(c,"candidateSource"))))r.quest=n(head,"source_id");
    }
    public void plan(long player,String source,Object value,Map<String,Object> context){
        var r=receipt(player);
        var out=fields(context,"playerQuestId","questId","playerItemId","sourceId","checkId","theftId","rewardSuppressed");
        if("QUEST_REWARD".equals(source) && context.get("playerQuestId") instanceof Number id)r.quest=id.longValue();
        out.put("source",source);
        var plan=value instanceof RewardPlan?object(json(value)):object(value);
        if(plan!=null){
            out.putAll(fields(plan,"original","adjusted"));
            var changes=new ArrayList<Map<String,Object>>();
            if(!Boolean.TRUE.equals(context.get("rewardSuppressed")) && plan.get("adjustments") instanceof List<?> rows)
                for(var change:rows)changes.add(fields(object(change),"effectId","sourceType","sourceId","resource","targetResource","mode","amount","before","after"));
            out.put("adjustments",changes);
        }
        r.plans.add(out);
    }
    public void acquire(long player,String kind,long instance,long config,long card,String source){
        receipt(player).cards.add(Map.of("kind",kind,"configId",config,"gameCardId",card,"instanceId",instance,"source",source));
    }
    public void record(long player,String type,Long instance,Long config,Integer amount,Map<String,Object> data){
        String source=Objects.toString(data.get("source"),"");
        // 仅采集实际兑现的事实，不按任务号或当前状态补造历史奖励。
        switch(type){
            case "FASHION_PLACED" -> {
                if("QUEST_037_FASHION".equals(source))receipt(player).specialRewards.add(
                        Map.of("type",type,"text","获得制衣卡 ×1"));
            }
            case "QUEST_RELEASE_GRANTED" -> receipt(player).specialRewards.add(
                    Map.of("type",type,"text","获得免费释放反派资格"));
            case "INVESTIGATION_DIFFICULTY" -> receipt(player).specialRewards.add(
                    Map.of("type",type,"text",s(data,"targetCellName")+"调查难度降低"+(-amount)+"点",
                            "targetCellId",n(data,"targetCellId"),"value",amount));
        }
        if("ITEM_ACQUIRED".equals(type) && !Set.of("SHOP_BUY","QUEST_EXCHANGE","ROCKHOOF_SWAP").contains(source))
            acquire(player,"ITEM",instance,config,n(data,"gameItemCardId"),source);
        if("PARTNER_ACQUIRED".equals(type) && !"QUEST_EXCHANGE".equals(data.get("grantSource")))
            acquire(player,"PARTNER",instance,config,n(data,"gamePartnerCardId"),Objects.toString(data.get("grantSource"),source));
        if(amount==null || !Set.of("COINS_GAINED","COINS_SPENT","PRESTIGE_GAINED","PRESTIGE_SPENT").contains(type))return;
        boolean system=RewardSettlementService.SOURCES.contains(source) || EXTRAS.contains(source)
                || "TREASURE_CONTINUE".equals(source) && amount>0;
        var line=fields(data,"playerQuestId","questInstanceId","questId","rewardId","checkId","playerItemId","effectId","fromPlayerId","toPlayerId","theftId","attackerCheckId","defenderCheckId");
        line.put("resource",type.startsWith("COINS")?"COINS":"PRESTIGE");
        line.put("source",source);line.put("delta",amount);
        line.put("category",TRANSFERS.contains(source)?"TRANSFER":system?"SYSTEM":"OTHER");
        receipt(player).postings.add(line);
    }
    private Map<String,Object> totals(Receipt r,String resource,long balance){
        long system=0,in=0,out=0,other=0;
        for(var line:r.postings)if(resource.equals(line.get("resource"))){
            long delta=n(line,"delta");
            switch(s(line,"category")){
                case "SYSTEM" -> system+=delta;
                case "TRANSFER" -> {if(delta>0)in+=delta;else out-=delta;}
                default -> other+=delta;
            }
        }
        return Map.of("systemGranted",system,"transferIn",in,"transferOut",out,"otherChange",other,
                "netChange",system+in-out+other,"balanceAfter",balance);
    }
    public Map<String,Object> view(EngineStore store,long game,long player,List<Long> created){
        var r=receipts.get(player);
        if(r==null && created.isEmpty())return null;
        var pending=new ArrayList<Map<String,Object>>();
        for(long id:created){
            var row=store.optional("SELECT kind,source_type,source_id,candidates_json FROM game_pending_reward WHERE game_id=? AND player_id=? AND id=? AND status='PENDING'",game,player,id);
            if(row==null)continue;
            var candidates=objects(row.get("candidates_json"));
            String kind=s(row,"kind"),source=s(row,"source_type");
            if(candidates.isEmpty() || "PARTNER_RECRUIT".equals(source))continue;
            if(!Set.of("ITEM","PARTNER","QUEST").contains(kind) && !("OPTIONAL".equals(kind) &&
                    (Set.of("PARTNER_QUEST_CHOICE","INVESTIGATION","CADANCE_TREASURE","REVIEW_BOSS_DEFEAT").contains(source)
                            || "TREASURE_CONTINUE".equals(source) && "REWARD".equals(s(candidates.get(0),"mode")))))continue;
            var choice=new LinkedHashMap<String,Object>();
            choice.put("rewardId",id);choice.put("kind",kind);choice.put("sourceType",source);choice.put("sourceId",row.get("source_id"));
            choice.put("claimCount",1);choice.put("candidateCount",candidates.size());pending.add(choice);
        }
        if(r==null)r=new Receipt();
        if(r.specialRewards.isEmpty() && r.plans.isEmpty() && r.cards.isEmpty() && pending.isEmpty() && r.postings.stream().allMatch(p->"OTHER".equals(p.get("category"))))return null;
        var p=store.player(game,player);
        var out=new LinkedHashMap<String,Object>();out.put("playerId",player);
        if(r.quest!=null)out.put("playerQuestId",r.quest);
        if(r.reward!=null)out.put("rewardId",r.reward);
        out.put("coins",totals(r,"COINS",n(p,"coins")));out.put("prestige",totals(r,"PRESTIGE",n(p,"prestige")));
        out.put("postings",r.postings);out.put("plans",r.plans);out.put("acquiredCards",r.cards);
        out.put("specialRewards",r.specialRewards);
        out.put("pendingChoices",pending);out.put("pendingClaimCount",pending.size());
        return out;
    }
}
