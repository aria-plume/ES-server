package com.ariaplume.es.game.engine.reward;
import com.ariaplume.es.game.engine.*;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
@Service
public class RewardSettlementService {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.ReviewSupport partnerGrants;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.reward.ItemRewardService itemRewards;

    static final Set<String> SOURCES=Set.of("WORK_REWARD","QUEST_REWARD","XUN_FIRST_WEATHER_FACTORY","OPENING_SKILL","TROPHY_SALE_REWARD","GEM_SALE_REWARD","THEFT_WORK_PAYOUT","PARTNER_SKILL_REWARD","JUICER_REWARD","RELIC_SALE_REWARD","BOSS_DEFEATED","BOSS_EXTRA_REWARD","DISCORD_CHAOS","HARMONY_SOURCE");
    private final RewardAdjuster adjuster;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineFacts facts;
    public RewardSettlementService(RewardAdjuster adjuster){this.adjuster=adjuster;}
    public RewardPlan prepare(long game,long player,String source,Map<String,Integer> base,Map<String,Object> context){if(!SOURCES.contains(source))throw new IllegalArgumentException("未分类的奖励来源："+source);return adjuster.adjust(game,player,source,base,context);}
    public RewardPlan grant(long game,long player,String resource,int amount,String source,Map<String,Object> context){var plan=prepare(game,player,source,Map.of(resource,amount),context);pay(game,player,source,plan,context);return plan;}
    public void payResources(long game,long player,String source,RewardPlan plan,Map<String,Object> context){
        com.ariaplume.es.history.service.GameOperationEventScope.current().rewardDisplay().plan(player,source,plan,context);
        var data=new LinkedHashMap<>(context);data.put("rewardPlan",plan);for(var key:List.of("COINS","PRESTIGE"))facts.resource(game,player,key,plan.adjusted().getOrDefault(key,0),source,data);}
    public void pay(long game,long player,String source,RewardPlan plan,Map<String,Object> context){
        for(var card:plan.cards())card.requireEnabledDelivery();
        commitPlan(game,player,plan);
        payResources(game,player,source,plan,context);
        payCardRewards(game,player,plan,context);
    }
    public long payCardRewards(long game,long player,RewardPlan plan,Map<String,Object> context){for(var card:plan.cards())card.requireEnabledDelivery();var scope=com.ariaplume.es.history.service.GameOperationEventScope.current();int before=scope.createdRewardIds(player).size();for(var card:plan.cards())payCard(game,player,card,plan,context);var after=scope.createdRewardIds(player);return after.size()>before?after.get(before):0;}
    public int payFrozenCards(long game,long player,Map<String,Object> frozen){
        var plan=object(frozen.get("rewardPlan"));var cards=new ArrayList<CardReward>();
        if(plan!=null && plan.get("cards") instanceof Collection<?> rows){for(var raw:rows){var row=object(raw);cards.add(new CardReward(CardReward.Kind.valueOf(s(row,"kind")),(int)n(row,"quantity"),(int)n(row,"candidateCount"),CardReward.Delivery.valueOf(s(row,"delivery")),row.get("configId") instanceof Number v?v.longValue():null,s(row,"source"),row.get("sourceId") instanceof Number v?v.longValue():null,row.get("actualCount") instanceof Number v?v.intValue():null));}}
        else if(n(frozen,"itemCount")>0)cards.add(new CardReward(CardReward.Kind.ITEM,(int)n(frozen,"itemCount"),frozen.get("rewardCandidateCount")==null?1:(int)n(frozen,"rewardCandidateCount"),CardReward.Delivery.CHOICE,null,"QUEST_REWARD",n(frozen,"playerQuestId"),null));
        for(var card:cards)card.requireEnabledDelivery();var scope=com.ariaplume.es.history.service.GameOperationEventScope.current();int before=scope.createdRewardIds(player).size();for(var card:cards)payCard(game,player,card,null,frozen);return scope.createdRewardIds(player).size()-before;
    }
    private void payCard(long game,long player,CardReward card,RewardPlan plan,Map<String,Object> context){card.requireEnabledDelivery();if(card.kind()==CardReward.Kind.PARTNER){for(int i=0;i<card.quantity();i++)partnerGrants.randomPartner(game,player,card.source());facts.event(game,player,"CARD_REWARD_PLAN_SETTLED","PLAYER",player,"REWARD",null,"SUCCESS",null,null,Map.of("rewardPlan",plan==null?Map.of():plan,"source",card.source()));return;}long id=card.sourceId()==null?sourceId(context):card.sourceId();if(card.delivery()==CardReward.Delivery.CHOICE)itemRewards.frozenChoices(game,player,card.quantity(),card.candidateCount(),card.source(),id,plan);else itemRewards.frozenItemGrants(game,player,card.quantity(),card.source(),id,plan);}
    public void commitPlan(long game,long player,RewardPlan plan){plan.adjustments().stream().map(RewardPlan.Adjustment::usageKey).filter(Objects::nonNull).distinct().forEach(key->com.ariaplume.es.game.engine.skill.SkillUsageService.claimOnce(store,game,player,key));}
    @org.springframework.beans.factory.annotation.Autowired private EngineStore store;
    private long sourceId(Map<String,Object> context){for(String key:List.of("playerQuestId","playerItemId","sourceId","checkId","theftId","targetCellId"))if(context.get(key) instanceof Number value)return value.longValue();throw new IllegalArgumentException("奖励缺少来源实例");}
    public void payFrozenQuest(long game,long player,Map<String,Object> frozen){
        com.ariaplume.es.history.service.GameOperationEventScope.current().rewardDisplay().plan(player,"QUEST_REWARD",frozen.get("rewardPlan"),frozen);
        var data=new LinkedHashMap<String,Object>();for(String key:List.of("playerQuestId","questId","questCode","rewardPlan"))if(frozen.containsKey(key))data.put(key,frozen.get(key));
        facts.resource(game,player,"COINS",Math.toIntExact(n(frozen,"coins")),"QUEST_REWARD",data);facts.resource(game,player,"PRESTIGE",Math.toIntExact(n(frozen,"prestige")),"QUEST_REWARD",data);
        var sources=com.ariaplume.es.game.engine.skill.PartnerPresentations.frozenRewards(frozen);
        if(sources.isEmpty())facts.resource(game,player,"COINS",Math.toIntExact(n(frozen,"partnerCoins")),"PARTNER_QUEST_REWARD",data);
        else for(var row:sources){var actual=new LinkedHashMap<>(data);actual.putAll(row);facts.resource(game,player,"COINS",Math.toIntExact(n(row,"coinsGranted")),"PARTNER_QUEST_REWARD",actual);}
    }
    public long itemChoice(long gameId,long playerId,int count,String source,Long sourceId) {
        if("OPENING_SKILL".equals(source)){var context=Map.<String,Object>of("sourceId",sourceId);var plan=prepare(gameId,playerId,source,Map.of("CANDIDATE_COUNT",count,"ITEM_COUNT",1),context);commitPlan(gameId,playerId,plan);payResources(gameId,playerId,source,plan,context);return payCardRewards(gameId,playerId,plan,context);}
        return itemRewards.frozenChoices(gameId,playerId,1,count,source,sourceId,null);
    }
    public void itemGrants(long game,long player,int count,String source,long sourceId){
        var context=Map.<String,Object>of("sourceId",sourceId);var plan=prepare(game,player,source,Map.of("ITEM_COUNT",count),context);pay(game,player,source,plan,context);
    }
}
