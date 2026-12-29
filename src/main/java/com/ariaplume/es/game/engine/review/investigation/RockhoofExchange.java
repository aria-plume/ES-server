package com.ariaplume.es.game.engine.review.investigation;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.action.EngineItemActions;
import com.ariaplume.es.game.engine.partner.PartnerIdentity;
import com.ariaplume.es.game.engine.pending.*;
import com.ariaplume.es.game.engine.resource.*;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.review.investigation.InvestigationReviewService.unavailable;

@Service
class RockhoofExchange {
    private static final String COST="ROCKHOOF_SWAP_COST";
    private static final String RESERVED="ROCKHOOF_PENDING";
    private final EngineStore store;
    private final EngineDecks decks;
    private final PendingQueue queue;
    private final PartnerIdentity identities;
    private final EngineItemActions actions;
    private final EngineInventory inventory;
    private final EngineItemState items;

    RockhoofExchange(EngineStore store,EngineDecks decks,PendingQueue queue,@Lazy PartnerIdentity identities,
                     @Lazy EngineItemActions actions,@Lazy EngineInventory inventory,@Lazy EngineItemState items) {
        this.store=store;
        this.decks=decks;
        this.queue=queue;
        this.identities=identities;
        this.actions=actions;
        this.inventory=inventory;
        this.items=items;
    }

    private boolean eligible(long game,long player,long instance) {
        var row=store.optional("SELECT partner_id FROM player_partner WHERE game_id=? AND player_id=? AND id=? AND status='ACTIVE'",
                game,player,instance);
        return row!=null && !identities.disabled(game,player)
                && "ROCKHOOF".equals(s(store.admitted(game,ResourceKind.PARTNER,n(row,"partner_id")),"partner_code"))
                && identities.partnerCount(game,player)==0;
    }

    private boolean exchangeable(long game,long item) {
        var config=store.admitted(game,ResourceKind.ITEM,item);
        return "SHOP".equals(s(config,"deck_type")) && !"GEM_SELL_DRAW_ITEMS_2".equals(s(config,"special_effect_id"));
    }

    void discarded(long game,Map<String,Object> data) {
        if (!"ITEM".equals(s(data,"deckType")) || COST.equals(s(data,"source"))) return;
        long card=n(data,"cardId");
        var target=store.optional("SELECT item_id FROM game_item_card WHERE game_id=? AND id=? AND card_status='DISCARD' "+
                "AND owner_player_id IS NULL AND player_item_id IS NULL",game,card);
        if (target==null || !exchangeable(game,n(target,"item_id"))) return;
        var rock=store.configs(game,ResourceKind.PARTNER,true).stream()
                .filter(p->"ROCKHOOF".equals(s(p,"partner_code"))).findFirst().orElse(null);
        if (rock==null) return;
        // 弃牌者不一定是石蹄持有者；原 FIFO 可在非本人回合处理自己的队首。
        var owner=store.optional("SELECT id,player_id FROM player_partner WHERE game_id=? AND partner_id=? AND status='ACTIVE'",
                game,n(rock,"id"));
        if (owner==null) return;
        long player=n(owner,"player_id"), instance=n(owner,"id");
        if (!eligible(game,player,instance)) return;
        var choices=new ArrayList<Map<String,Object>>();
        for (var pay:store.rows("SELECT p.* FROM player_item p JOIN game_item_card c ON c.game_id=p.game_id "+
                "AND c.id=p.item_card_id AND c.owner_player_id=p.player_id AND c.player_item_id=p.id AND c.item_id=p.item_id "+
                "AND c.card_status=p.location WHERE p.game_id=? AND p.player_id=? AND p.location IN('HAND','EQUIPPED') ORDER BY p.id",game,player)) {
            if (!exchangeable(game,n(pay,"item_id"))) continue;
            choices.add(Map.of("cardId",choices.size()+1,"payPlayerItemId",n(pay,"id"),"payCardId",n(pay,"item_card_id"),
                    "payItemId",n(pay,"item_id"),"discardCardId",card,"discardItemId",n(target,"item_id"),"playerPartnerId",instance));
        }
        if (choices.isEmpty()) return;
        // 同一事务后续仍可能耗尽牌堆；锁住这张弃牌，避免回洗后按同款错拿。
        decks.lifecycle().transition(game,DeckKind.ITEM,card,"DISCARD",RESERVED,Map.of("owner_player_id",player));
        queue.enqueue(game,player,"OPTIONAL","ROCKHOOF_SWAP",card,choices);
    }

    void swap(PendingRequest r) {
        long game=r.game(), player=r.player(), card=n(r.head(),"source_id");
        var target=store.one("SELECT item_id FROM game_item_card WHERE game_id=? AND id=? AND owner_player_id=? "+
                "AND card_status=? AND player_item_id IS NULL FOR UPDATE",game,card,player,RESERVED);
        if (r.abandon()) {
            decks.lifecycle().transition(game,DeckKind.ITEM,card,RESERVED,"DISCARD",Collections.singletonMap("owner_player_id",null));
            return;
        }
        var choice=r.card();
        long incoming=n(target,"item_id");
        if (!eligible(game,player,n(choice,"playerPartnerId")) || n(choice,"discardCardId")!=card
                || n(choice,"discardItemId")!=incoming || !exchangeable(game,incoming))
            throw unavailable("石蹄或原弃牌已不可用");
        var pay=actions.owned(game,player,n(choice,"payPlayerItemId"));
        if (n(pay,"item_card_id")!=n(choice,"payCardId") || n(pay,"item_id")!=n(choice,"payItemId")
                || !exchangeable(game,n(pay,"item_id"))) throw unavailable("交换支付物已改变");
        actions.change(game,player,pay,"DISCARD",COST);
        store.changed("UPDATE game_item_card SET discard_reason=NULL WHERE game_id=? AND id=? AND card_status=?",game,card,RESERVED);
        inventory.acquireItem(game,player,card,incoming,RESERVED,r.source());
        items.validateHoldings(game,player);
    }
}
