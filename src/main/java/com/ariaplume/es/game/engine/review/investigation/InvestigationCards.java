package com.ariaplume.es.game.engine.review.investigation;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.pending.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.review.ReviewSupport;
import com.ariaplume.es.game.engine.review.boss.BossReviewService;
import com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestReviewService;
import com.ariaplume.es.game.engine.reward.RewardSettlementService;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.review.investigation.InvestigationReviewService.unavailable;

@Service
class InvestigationCards {
    private static final Set<String> PARTNERS=Set.of("THORAX","STARSWIRL","FLURRY_HEART","AUTUMN_BLAZE","ROCKHOOF");
    private static final Map<String,String> QUESTS=Map.of(
            "INV_QUEST_ALICORN_SUPREMACY","OFFICIAL_QUEST_067",
            "INV_QUEST_UNFINISHED_MAGIC","OFFICIAL_QUEST_068",
            "INV_QUEST_CANT_STOP","OFFICIAL_QUEST_071",
            "INV_QUEST_DESTINY_SPELL","OFFICIAL_QUEST_073",
            "INV_QUEST_FRIENDSHIP_AMBASSADOR","OFFICIAL_QUEST_069",
            "INV_QUEST_FEIGNED_RETREAT","OFFICIAL_QUEST_070",
            "INV_QUEST_MYSTERY_RESCUER","OFFICIAL_QUEST_072",
            "INV_QUEST_BABY_ALICORN_CARE","OFFICIAL_QUEST_074");
    private static final Map<String,Long> ITEMS=Map.of("INV_ITEM_BADGE",1033L,"INV_ITEM_TWILIGHT_SCEPTER",1034L,"INV_ITEM_SOUND_SYSTEM",1035L,"INV_ITEM_HARMONY_SOURCE",1036L,"INV_ITEM_WISH_BOOK",1037L,"INV_ITEM_JUICER",1038L,"INV_ITEM_RELIC",1039L);
    private static final Map<Long,String> ITEM_EFFECTS=Map.of(1033L,"BADGE_TURN_START_SPEND_ALL_ACTION_MOVE_ANYWHERE",1034L,"TWILIGHT_SCEPTER_NO_PARTNER_CHECK_DIFFICULTY_MINUS_1",1035L,"SOUND_SYSTEM_PARTNER_POINT_GAIN_DJ_OCTAVIA",1036L,"HARMONY_SOURCE_DEFEAT_VILLAIN_GAIN_PRESTIGE_10",1037L,"WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE",1038L,"JUICER_TURN_START_GAIN_COINS_2",1039L,"RELIC_SELL_CHOOSE_PRESTIGE_5_OR_COINS_15");
    private static final List<String> ALTERNATIVES=List.of("CARD","COINS","PRESTIGE");
    private final EngineStore store;
    private final EngineDecks decks;
    private final EngineFacts facts;
    private final PendingQueue queue;
    private final ReviewSupport support;
    private final BossReviewService bosses;
    private final PartnerQuestReviewService quests;
    private final RewardSettlementService rewards;
    private final InvestigationPartners partners;

    InvestigationCards(EngineStore store, EngineDecks decks, @Lazy EngineFacts facts, PendingQueue queue,
                       @Lazy ReviewSupport support, @Lazy BossReviewService bosses,
                       @Lazy PartnerQuestReviewService quests, @Lazy RewardSettlementService rewards,
                       @Lazy InvestigationPartners partners) {
        this.store=store;
        this.decks=decks;
        this.facts=facts;
        this.queue=queue;
        this.support=support;
        this.bosses=bosses;
        this.quests=quests;
        this.rewards=rewards;
        this.partners=partners;
    }

    static boolean admit(Map<String,Object> config) {
        String code=Objects.toString(config.get("card_code"),"");
        if (n(config,"target_id")<=0) return false;
        String target=s(config,"target_type");
        return switch (Objects.toString(config.get("card_type"),"")) {
            case "PARTNER" -> "PARTNER".equals(target) && code.startsWith("INV_PARTNER_")
                    && PARTNERS.contains(code.substring("INV_PARTNER_".length()));
            case "BOSS" -> "BOSS".equals(target) && "INV_BOSS_SHADOW_LOCK".equals(code);
            case "ITEM" -> "ITEM".equals(target) && ITEMS.containsKey(code) && n(config,"target_id")==ITEMS.get(code);
            case "TREASURE_QUEST" -> "QUEST".equals(target) && QUESTS.containsKey(code);
            default -> false;
        };
    }

    private Map<String,Object> config(long game,long template) {
        var config=store.admitted(game,ResourceKind.TREASURE,template);
        if (!admit(config)) throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED);
        String code=s(config,"card_code");
        long target=n(config,"target_id");
        ResourceKind kind=ResourceKind.valueOf(s(config,"target_type"));
        var actual=store.admitted(game,kind,target);
        boolean matches=switch (kind) {
            case PARTNER -> "INVESTIGATION".equals(s(actual,"source_deck"))
                    && code.equals("INV_PARTNER_"+s(actual,"partner_code"));
            case BOSS -> "SHADOW_LOCK".equals(s(actual,"boss_code"));
            case ITEM -> "INVESTIGATION".equals(s(actual,"deck_type")) && ITEMS.get(code)==target
                    && Objects.equals(ITEM_EFFECTS.get(target),s(actual,"special_effect_id")) && n(actual,"deck_copy_count")==1;
            case QUEST -> "TREASURE".equals(s(actual,"quest_pool_type")) && QUESTS.get(code).equals(s(actual,"quest_code"));
            default -> false;
        };
        if (!matches) throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"宝藏目标与本局副本不一致");
        return config;
    }

    long draw(long game,long player,String source,long sourceId,int count) {
        var excluded=new HashSet<Long>();
        for(var card:store.rows("SELECT id,investigation_card_id FROM game_investigation_card WHERE game_id=? AND card_status='DECK'",game)){
            var c=config(game,n(card,"investigation_card_id"));
            if("ITEM".equals(s(c,"card_type")) && !support.itemAvailable(game,n(c,"target_id")))excluded.add(n(card,"id"));
        }
        var drawn=decks.lifecycle().drawExcept(game,DeckKind.TREASURE,count,player,source,excluded);
        if (drawn.isEmpty()) return 0;
        boolean alternate="INVESTIGATION".equals(source) && partners.team(game,player).bondMember("STARSWIRL");
        var candidates=new ArrayList<Map<String,Object>>();
        for (var card:drawn) {
            long id=n(card,"id"), template=n(card,"investigation_card_id");
            var c=config(game,template);
            var candidate=Map.<String,Object>of("cardId",id,"investigationCardId",template,
                    "cardCode",s(c,"card_code"),"cardType",s(c,"card_type"),"cardName",s(c,"card_name"),
                    "targetId",n(c,"target_id"),"starswirlRewards",alternate?ALTERNATIVES:List.of("CARD"));
            candidates.add(candidate);
            facts.event(game,player,"INVESTIGATION_CARD_DRAWN","INVESTIGATION_CARD",id,"TREASURE",template,
                    "SUCCESS","CARD_STATUS",null,Map.of("source",source,"sourceId",sourceId,"gameInvestigationCardId",id,
                            "investigationCardId",template,"cardCode",s(c,"card_code")));
        }
        return queue.enqueue(game,player,"OPTIONAL",source,sourceId,candidates);
    }

    void resolve(PendingRequest r) {
        long game=r.game(), player=r.player();
        var back=new ArrayList<Long>();
        for (var candidate:r.candidates()) {
            long id=n(candidate,"cardId");
            store.one("SELECT id FROM game_investigation_card WHERE game_id=? AND owner_player_id=? AND id=? "+
                    "AND investigation_card_id=? AND card_status='DRAWN' FOR UPDATE",game,player,id,n(candidate,"investigationCardId"));
            if (r.abandon() || n(r.card(),"cardId")!=id) back.add(id);
        }
        if (!r.abandon()) {
            long id=n(r.card(),"cardId"), template=n(r.card(),"investigationCardId");
            var c=config(game,template);
            String mode=Objects.toString(r.payload().getOrDefault("starswirlReward","CARD"),"");
            if (!ALTERNATIVES.contains(mode)) throw new BusinessException(ErrorCode.PARAM_INVALID,"未知宝藏领取方式");
            if ("CARD".equals(mode)) {
                grant(game,player,c,r.source());
                decks.lifecycle().transition(game,DeckKind.TREASURE,id,"DRAWN","RESOLVED",Map.of("owner_player_id",player));
                facts.event(game,player,"INVESTIGATION_CARD_RESOLVED","INVESTIGATION_CARD",id,"TREASURE",template,
                        "SUCCESS","CARD_STATUS",null,Map.of("source",r.source(),"rewardId",r.id(),"cardCode",s(c,"card_code"),
                                "gameInvestigationCardId",id,"investigationCardId",template,"targetId",n(c,"target_id")));
            } else {
                if (!"INVESTIGATION".equals(r.source()) || !ALTERNATIVES.equals(r.card().get("starswirlRewards"))
                        || !partners.team(game,player).bondMember("STARSWIRL"))
                    throw unavailable("星璇只能替代本人本次调查所得的宝藏");
                rewards.grant(game,player,mode,"COINS".equals(mode)?10:5,"PARTNER_SKILL_REWARD",
                        Map.of("sourceId",id,"rewardId",r.id(),"effectId","STARSWIRL_INVESTIGATION_SKIP_CARD_REWARD"));
                back.add(id);
            }
        }
        // 只有兑现的宝藏保留归属计折合声望；放弃、替代和未选都归还同一批真实候选。
        decks.lifecycle().returnCandidates(game,DeckKind.TREASURE,back,"DRAWN",player,r.source(),r.id());
    }

    private void grant(long game,long player,Map<String,Object> c,String source) {
        long target=n(c,"target_id");
        switch (s(c,"card_type")) {
            case "PARTNER" -> support.grantPartner(game,player,target,source);
            case "ITEM" -> support.grantItem(game,player,target,source);
            case "BOSS" -> bosses.grantShadow(game,player);
            case "TREASURE_QUEST" -> quests.grantTreasureQuest(game,player,target);
            default -> throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED);
        }
    }
}
