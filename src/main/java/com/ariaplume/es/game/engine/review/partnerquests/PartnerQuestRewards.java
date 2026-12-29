package com.ariaplume.es.game.engine.review.partnerquests;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.action.PartnerRosterService;
import com.ariaplume.es.game.engine.reward.RewardSettlementService;
import com.ariaplume.es.game.publicoperation.GamePublicOperations;
import com.ariaplume.es.game.engine.pending.*;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.*;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestRules.*;

@Service
public class PartnerQuestRewards {
    private static final String SOURCE="PARTNER_QUEST_CHOICE";
    private final EngineStore store;
    private final EngineDecks decks;
    private final EngineFacts facts;
    private final PendingQueue queue;
    private final EngineQuests quests;
    private final PartnerRosterService roster;
    private final RewardSettlementService payouts;
    private final GamePublicOperations operations;

    public PartnerQuestRewards(EngineStore store,@Lazy EngineDecks decks,@Lazy EngineFacts facts,@Lazy PendingQueue queue,
            @Lazy EngineQuests quests,@Lazy PartnerRosterService roster,@Lazy RewardSettlementService payouts,@Lazy GamePublicOperations operations) {
        this.store=store; this.decks=decks; this.facts=facts; this.queue=queue;
        this.quests=quests; this.roster=roster; this.payouts=payouts; this.operations=operations;
    }

    public void deferTreasure(long game,long player,long quest,long card) {
        queue.enqueue(game,player,"OPTIONAL",SOURCE,card,List.of(Map.of("cardId",card,"questId",quest,"candidateSource","TREASURE_QUEST")));
    }

    // 按已冻结的普通任务本体再付一份，不重新调伙伴奖励分发器，不重新消耗次数。
    public void repeatOrdinary(long game,long player,Map<String,Object> frozen,long solo) {
        if(Boolean.TRUE.equals(frozen.get("rewardSuppressed")))return;
        long id=n(frozen,"playerQuestId");
        var source=Map.<String,Object>of("playerQuestId",id,"soloPlayerQuestId",solo,"questId",n(frozen,"questId"));
        int coins=Math.toIntExact(n(frozen,"coins")), prestige=Math.toIntExact(n(frozen,"prestige"));
        facts.resource(game,player,"COINS",coins,"QUEST_SOLO_BONUS",source);
        facts.resource(game,player,"PRESTIGE",prestige,"QUEST_SOLO_BONUS",source);
        int pending=payouts.payFrozenCards(game,player,frozen);
        addPaid(game,id,coins,prestige,pending);
    }

    private void addPaid(long game,long id,int coins,int prestige,int pending) {
        var row=store.one("SELECT settlement_json FROM game_quest_runtime WHERE game_id=? AND player_quest_id=?",game,id);
        var actual=new LinkedHashMap<>(object(row.get("settlement_json")));
        actual.put("coins",Math.addExact(n(actual,"coins"),coins));
        actual.put("prestige",Math.addExact(n(actual,"prestige"),prestige));
        actual.put("pendingItemRewardCount",Math.addExact(n(actual,"pendingItemRewardCount"),pending));
        store.changed("UPDATE game_quest_runtime SET settlement_json=? WHERE game_id=? AND player_quest_id=?",json(actual),game,id);
    }

    public void contestOrPayment(long game,long player,Map<String,Object> config,long instance,Map<String,Object> proof,boolean doubled) {
        String code=s(config,"quest_code");
        int count=doubled?2:1;
        if(CONTESTS.contains(code) && !(proof.get("won") instanceof Boolean))throw unavailable("缺少服务端比赛胜负凭据");
        if(CONTESTS.contains(code) && !Boolean.TRUE.equals(proof.get("won"))) {
            int coins=Math.multiplyExact(count,Math.toIntExact(n(config,"reward_failure_coins")));
            if(coins>0) {
                facts.resource(game,player,"COINS",coins,"QUEST_CONTEST_BASIC",Map.of("playerQuestId",instance));
                addPaid(game,instance,coins,0,0);
            }
            return;
        }
        for(int i=0;i<count;i++) {
            var cards=decks.lifecycle().draw(game,DeckKind.PARTNER,1,player,SOURCE);
            var choices=new ArrayList<Map<String,Object>>();
            if(!cards.isEmpty()) {
                var card=cards.get(0);
                choices.add(Map.of("cardId",n(card,"id"),"partnerId",n(card,"partner_id"),"candidateSource","PARTNER"));
            }
            // 0 是资源选项，不与任何实卡主键重合。空堆只剩声望，不伪造伙伴。
            choices.add(Map.of("cardId",0L,"prestige",4,"candidateSource","PRESTIGE"));
            queue.enqueue(game,player,"OPTIONAL",SOURCE,instance,choices);
        }
    }

    public PendingHandling resolve(PendingRequest r) {
        if(!"OPTIONAL".equals(r.kind()) || !SOURCE.equals(r.source()) || r.candidates().isEmpty())
            throw unavailable("不是伙伴任务队首");
        if(!Set.of("rewardId","cardId","abandon").containsAll(r.payload().keySet())
                || id(r.payload(),"rewardId")!=r.id()
                || r.payload().containsKey("abandon") && !(r.payload().get("abandon") instanceof Boolean)
                || r.abandon() && r.payload().containsKey("cardId"))
            throw unavailable("请只提交队首奖励和一个候选或放弃");
        if(!r.abandon()) {
            Object chosen=r.payload().get("cardId");
            if(!(chosen instanceof Long || chosen instanceof Integer) || ((Number)chosen).longValue()!=n(r.card(),"cardId"))
                throw unavailable("候选标识不是合法整数");
        }
        long game=r.game(), player=r.player();
        var head=queue.head(game);
        if(head==null || n(head,"id")!=r.id() || n(head,"player_id")!=player)throw unavailable("队首已变化");
        var first=r.candidates().get(0);
        if("TREASURE_QUEST".equals(s(first,"candidateSource"))) {
            long id=n(first,"cardId");
            if(r.abandon())decks.lifecycle().discard(game,DeckKind.QUEST,id,"PENDING",player,"TREASURE_ABANDONED",Map.of());
            else quests.acceptReward(game,player,n(first,"questId"),id,"INVESTIGATION");
        } else {
            long instance=n(r.head(),"source_id");
            store.one("SELECT id FROM player_quest WHERE game_id=? AND player_id=? AND id=? AND status='COMPLETED'",game,player,instance);
            var partner=r.candidates().stream().filter(c->"PARTNER".equals(s(c,"candidateSource"))).findFirst().orElse(null);
            if(partner!=null) {
                long card=n(partner,"cardId"), partnerId=n(partner,"partnerId");
                store.one("SELECT id FROM game_partner_card WHERE game_id=? AND id=? AND partner_id=? AND owner_player_id=? "
                        +"AND card_status='PENDING' AND player_partner_id IS NULL",game,card,partnerId,player);
                if(!r.abandon() && n(r.card(),"cardId")==card) {
                    decks.lifecycle().transition(game,DeckKind.PARTNER,card,"PENDING","OFFER",Map.of("owner_player_id",player));
                    roster.join(game,player,Map.of("cardId",card,"partnerId",partnerId,"grantSource",SOURCE),"REVIEW_PARTNER_GRANT");
                } else decks.lifecycle().returnCandidates(game,DeckKind.PARTNER,List.of(card),"PENDING",player,SOURCE,r.id());
            }
            if(!r.abandon() && "PRESTIGE".equals(s(r.card(),"candidateSource"))) {
                facts.resource(game,player,"PRESTIGE",4,SOURCE,Map.of("playerQuestId",instance,"rewardId",r.id()));
                addPaid(game,instance,0,4,0);
            }
        }
        PendingContext.finish(game,r.id(),r.abandon()?"ABANDONED":"CLAIMED",true,null);
        PendingContext.afterClose(()->{
            operations.reward(game,player,r.id(),r.kind(),r.abandon()?null:r.card(),r.abandon(),null);
            facts.event(game,player,r.abandon()?"REWARD_ABANDONED":"REWARD_CLAIMED","REWARD",r.id(),r.kind(),
                    r.abandon()?null:n(r.card(),"cardId"),"SUCCESS","REWARD_STATUS",null,
                    Map.of("source",SOURCE,"rewardId",r.id(),"choice",r.abandon()?"ABANDON":s(r.card(),"candidateSource")));
        });
        return PendingContext.outcome(null);
    }
}
