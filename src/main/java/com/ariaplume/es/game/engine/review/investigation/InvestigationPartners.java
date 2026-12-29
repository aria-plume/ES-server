package com.ariaplume.es.game.engine.review.investigation;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.action.PartnerRosterService;
import com.ariaplume.es.game.engine.partner.*;
import com.ariaplume.es.game.engine.pending.*;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.skill.SkillUsageService;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.review.investigation.InvestigationReviewService.unavailable;

@Service
class InvestigationPartners {
    private final EngineStore store;
    private final EngineDecks decks;
    private final PendingQueue queue;
    private final PartnerIdentity identities;
    private final PartnerRosterService roster;
    private final EngineItemState items;
    private final EngineQuests quests;
    private final InvestigationCards cards;
    private final RockhoofExchange rockhoof;

    InvestigationPartners(EngineStore store,EngineDecks decks,PendingQueue queue,@Lazy PartnerIdentity identities,
                          @Lazy PartnerRosterService roster,@Lazy EngineItemState items,@Lazy EngineQuests quests,
                          InvestigationCards cards,RockhoofExchange rockhoof) {
        this.store=store;
        this.decks=decks;
        this.queue=queue;
        this.identities=identities;
        this.roster=roster;
        this.items=items;
        this.quests=quests;
        this.cards=cards;
        this.rockhoof=rockhoof;
    }

    PartnerSnapshot team(long game,long player) {
        return PartnerSnapshot.load(store,identities,game,player,Set.of());
    }

    void start(long game,long player) {
        var state=store.state(game);
        if (!"START".equals(s(state,"phase")) || n(state,"current_player_id")!=player) return;
        for (var member:team(game,player).members()) {
            if (!member.identity().skills()) continue;
            switch (member.code()) {
                case "PRINCESS_CADANCE" -> {
                    if (claim(game,player,"CADANCE_TREASURE:"+n(member.owned(),"partner_card_id")))
                        cards.draw(game,player,"CADANCE_TREASURE",member.instance(),3);
                }
                case "THORAX" -> {
                    if (claim(game,player,"THORAX_REPLACE:"+n(member.owned(),"partner_card_id")))
                        reveal(game,player,member.instance());
                }
                case "FLURRY_HEART" -> acceptIfEmpty(game,player);
            }
        }
    }

    private boolean claim(long game,long player,String key) {
        if (SkillUsageService.triggered(store,game,player,key)) return false;
        SkillUsageService.claimOnce(store,game,player,key);
        return true;
    }

    void fact(long game,long player,String event,Map<String,Object> data) {
        switch (event) {
            case "DECK_CARD_DISCARDED" -> rockhoof.discarded(game,data);
            case "QUEST_COMPLETED","QUEST_ABANDONED","QUEST_TERMINATED" -> {
                var state=store.state(game);
                if (n(state,"current_player_id")==player && Set.of("MIDDLE","START").contains(s(state,"phase"))
                        && team(game,player).bondMember("FLURRY_HEART")) acceptIfEmpty(game,player);
            }
        }
    }

    private void acceptIfEmpty(long game,long player) {
        if (!store.rows("SELECT id FROM player_quest WHERE game_id=? AND player_id=? "+
                "AND status IN('IN_PROGRESS','READY_TO_SETTLE','READY_TO_SUBMIT')",game,player).isEmpty()) return;
        long turn=n(store.clock(game,player),"personal_turn_no");
        if (!claim(game,player,"FLURRY_EMPTY:"+turn)) return;
        var drawn=decks.lifecycle().draw(game,DeckKind.QUEST,1,player,"FLURRY_EMPTY");
        if (drawn.isEmpty()) return;
        var card=drawn.get(0);
        long quest=n(card,"quest_id");
        if (!"PUBLIC".equals(s(store.admitted(game,ResourceKind.QUEST,quest),"quest_pool_type")))
            throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"普通任务堆混入专属任务");
        quests.acceptReward(game,player,quest,n(card,"id"),"FLURRY_EMPTY");
    }

    private void reveal(long game,long player,long instance) {
        var drawn=new ArrayList<>(decks.lifecycle().draw(game,DeckKind.PARTNER,3,player,"THORAX_REPLACE"));
        // 加抽只看最初三张，不受已有羁绊对象、招募翻牌加成或加抽结果影响。
        if (drawn.stream().anyMatch(card->Set.of("STARLIGHT_GLIMMER","TRIXIE").contains(code(game,n(card,"partner_id")))))
            drawn.addAll(decks.lifecycle().draw(game,DeckKind.PARTNER,1,player,"THORAX_EXTRA"));
        var choices=new ArrayList<Map<String,Object>>();
        for (var card:drawn) {
            long partner=n(card,"partner_id");
            choices.add(Map.of("cardId",n(card,"id"),"partnerId",partner,"partnerCode",code(game,partner)));
        }
        if (!choices.isEmpty()) queue.enqueue(game,player,"OPTIONAL","THORAX_REPLACE",instance,choices);
    }

    private String code(long game,long id) {
        var config=store.admitted(game,ResourceKind.PARTNER,id);
        // 和煦光流是反派身份，但确属普通伙伴堆；不能用身份代替牌堆来源。
        if (!"NORMAL".equals(s(config,"source_deck")))
            throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"幻型只可从普通伙伴堆抽牌");
        return s(config,"partner_code");
    }

    void replace(PendingRequest r) {
        long game=r.game(), player=r.player(), source=n(r.head(),"source_id");
        if (!r.abandon()) {
            if (team(game,player).members().stream().noneMatch(m->m.instance()==source
                    && "THORAX".equals(m.code()) && m.identity().skills())) throw unavailable("幻型来源已离队或失效");
            long id=n(r.card(),"cardId"), partner=n(r.card(),"partnerId");
            store.one("SELECT id FROM game_partner_card WHERE game_id=? AND id=? AND partner_id=? "+
                    "AND owner_player_id=? AND card_status='PENDING' FOR UPDATE",game,id,partner,player);
            if (!code(game,partner).equals(s(r.card(),"partnerCode"))) throw unavailable("幻型候选不一致");
            String reason=items.rosterChangeReason(game,player,partner,source,Set.of());
            if (reason!=null) throw new BusinessException(ErrorCode.GAME_REWARD_CAPACITY,reason);
            roster.dismissForSkill(game,player,source,r.source());
            decks.lifecycle().transition(game,DeckKind.PARTNER,id,"PENDING","OFFER",Map.of("owner_player_id",player));
            var selected=new LinkedHashMap<>(r.card());
            selected.put("grantSource",r.source());
            roster.join(game,player,selected,"REVIEW_PARTNER_GRANT");
        }
        var back=r.candidates().stream().map(c->n(c,"cardId"))
                .filter(id->r.abandon() || id!=n(r.card(),"cardId")).toList();
        decks.lifecycle().returnCandidates(game,DeckKind.PARTNER,back,"PENDING",player,r.source(),r.id());
    }

    void swap(PendingRequest request) {rockhoof.swap(request);}
}
