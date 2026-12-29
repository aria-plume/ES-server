package com.ariaplume.es.game.engine.review.economy;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.partner.PartnerIdentity;
import com.ariaplume.es.game.engine.pending.PendingQueue;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.review.ReviewModule;
import com.ariaplume.es.game.engine.review.team.TeamReviewService;
import com.ariaplume.es.game.engine.reward.*;
import com.ariaplume.es.game.engine.skill.*;
import com.ariaplume.es.game.engine.turn.EngineSettlement;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.skill.SkillContext.Timing.*;

@Service
public class EconomyReviewService implements ReviewModule {
    private static final String WIN="BOND_TWILIGHT_M6_IMMEDIATE_WIN";
    private static final String ADVENTURE="BOND_DARING_SOLO_RECRUIT_ACCEPT_QUEST";
    private final EngineStore store;
    private final SkillEligibility eligibility;
    private final PartnerIdentity identities;
    @Autowired @Lazy private SkillDispatcher skills;
    @Autowired @Lazy private RewardSettlementService rewards;
    @Autowired @Lazy private EngineDecks decks;
    @Autowired @Lazy private PendingQueue queue;
    @Autowired @Lazy private TeamReviewService team;
    @Autowired @Lazy private EngineSettlement settlement;
    @Autowired private GamePlayerMapper players;
    @Autowired @Lazy private PartnerPresentations presentations;

    public EconomyReviewService(EngineStore store,SkillEligibility eligibility,PartnerIdentity identities){
        this.store=store;
        this.eligibility=eligibility;
        this.identities=identities;
    }

    @Override public String key(){return "economy";}
    @Override public Map<String,Object> view(long game,long player){
        var quote=dismissal(game,player);
        return Map.of("reviewStatus","UNREVIEWED_LOCAL","questLimit",questLimit(game,player),
                "exchangeSocialPerGroup",exchangeCost(game,player),"dismissalSocial",quote.social(),
                "dismissalPrestige",quote.prestige());
    }
    public int questLimit(long game,long player){
        return skills.dispatch(SkillContext.of(game,player,CAPACITY,Map.of())).stream()
                .mapToInt(r->Math.toIntExact(n(r.values(),"questLimit"))).reduce(EngineQuests.MAX_HELD_QUESTS,Math::max);
    }
    // 石灰的新增份额固定随机一张，不继承任务本身的多选数量，也不在提交时重新判定独行。
    public RewardPlan freezeQuestDelivery(RewardPlan plan){
        int count=plan.contribution(EconomyPassives.STONE,"ITEM_COUNT");
        if(count==0)return plan;
        var cards=new ArrayList<CardReward>();
        var audit=new ArrayList<>(plan.cardAdjustments());
        for(var card:plan.cards()){
            if(card.kind()!=CardReward.Kind.ITEM || card.delivery()!=CardReward.Delivery.CHOICE || count==0){
                cards.add(card);
                continue;
            }
            int split=Math.min(count,card.quantity());
            if(card.quantity()>split)cards.add(new CardReward(card.kind(),card.quantity()-split,card.candidateCount(),
                    card.delivery(),null,card.source(),card.sourceId(),null));
            cards.add(new CardReward(card.kind(),split,1,CardReward.Delivery.RANDOM,null,card.source(),card.sourceId(),null));
            count-=split;
        }
        var source=plan.adjustments().stream().filter(a->EconomyPassives.STONE.equals(a.effectId())).findFirst().orElseThrow();
        audit.add(new RewardPlan.CardAdjustment(source.effectId(),source.sourceType(),source.sourceId(),plan.cards(),cards));
        return new RewardPlan(plan.original(),plan.adjustments(),plan.adjusted(),plan.originalCards(),audit,cards);
    }
    public int exchangeCost(long game,long player){
        return Math.max(1,2-skills.sum(SkillContext.of(game,player,ACTION_ELIGIBILITY,Map.of("action","RESOURCE_EXCHANGE")),"exchangeDiscount"));
    }
    public record Dismissal(int social,int prestige,long instance,String effect){}
    public Dismissal dismissal(long game,long player){
        for(var r:skills.dispatch(SkillContext.of(game,player,ACTION_ELIGIBILITY,Map.of("action","DISMISS_PARTNER")))){
            if(r.values().containsKey("dismissalSocial"))return new Dismissal(Math.toIntExact(n(r.values(),"dismissalSocial")),
                    Math.toIntExact(n(r.values(),"dismissalPrestige")),r.sourceId(),r.effectId());
        }
        return new Dismissal(2,0,0,null);
    }
    public void afterDismissal(long game,long player,Dismissal quote,long dismissed){
        if(quote.prestige()==0)return;
        var data=Map.<String,Object>of("sourceId",quote.instance(),"skillEffectId",quote.effect(),"dismissedPlayerPartnerId",dismissed);
        rewards.grant(game,player,"PRESTIGE",quote.prestige(),"PARTNER_SKILL_REWARD",data);
        presentations.effect(game,player,quote.instance(),quote.effect(),data);
    }

    @Override public void start(long game,long player){
        var state=store.state(game);
        if(!"START".equals(s(state,"phase")) || n(state,"current_player_id")!=player)return;
        var session=store.one("SELECT status,state_version FROM game_session WHERE id=?",game);
        if(!"RUNNING".equals(s(session,"status")))return;
        var sources=eligibility.partners(SkillContext.of(game,player,BOND_START,Map.of()));
        // 胜利先于创建新队首，未集齐时绝不消耗次数。
        for(var source:sources)if(WIN.equals(s(source.skill(),"effect_id")) && team.m6Present(game)){
            if(!claim(game,player,source))return;
            presentations.effect(game,player,source.instance(),WIN,Map.of());
            settlement.finishGameImmediately(game,players.selectById(player),n(session,"state_version"),WIN);
            return;
        }
        for(var source:sources)if(ADVENTURE.equals(s(source.skill(),"effect_id"))){
            if(!justRecruited(game,player,source.instance()) || identities.partnerCount(game,player)!=0 || !claim(game,player,source))continue;
            var drawn=decks.lifecycle().draw(game,DeckKind.QUEST,1,player,"DARING_DO");
            if(drawn.isEmpty())return;
            var card=drawn.get(0);
            long quest=n(card,"quest_id");
            var candidate=Map.<String,Object>of("cardId",n(card,"id"),"questId",quest,"configuration",store.admitted(game,ResourceKind.QUEST,quest));
            long reward=queue.enqueue(game,player,"QUEST","DARING_DO",source.instance(),List.of(candidate));
            presentations.effect(game,player,source.instance(),ADVENTURE,Map.of("rewardId",reward,"questId",quest));
            return;
        }
    }
    private boolean justRecruited(long game,long player,long instance){
        return store.optional("""
                SELECT a.player_partner_id FROM game_partner_activation a JOIN game_event_log e
                ON e.game_id=a.game_id AND e.player_id=a.player_id AND e.target_id=a.player_partner_id
                WHERE a.game_id=? AND a.player_id=? AND a.player_partner_id=? AND a.effective_personal_turn=?
                AND e.target_type='PLAYER_PARTNER' AND e.event_type='PARTNER_RECRUITED' AND e.result_type='SUCCESS'
                LIMIT 1
                """,game,player,instance,n(store.clock(game,player),"personal_turn_no"))!=null;
    }
    private boolean claim(long game,long player,SkillEligibility.Source source){
        String key=Objects.requireNonNullElse(BondResolver.usageKey(source.skill()),"BOND:"+s(source.skill(),"effect_id"));
        if(SkillUsageService.triggered(store,game,player,key))return false;
        SkillUsageService.claimOnce(store,game,player,key);
        return true;
    }
}
