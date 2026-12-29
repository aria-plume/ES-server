package com.ariaplume.es.game.engine.review.partnerquests;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.action.EngineOpponentTargets;
import com.ariaplume.es.game.engine.action.PartnerRosterService;
import com.ariaplume.es.game.engine.partner.PartnerIdentity;
import com.ariaplume.es.game.engine.resource.*;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestRules.*;

@Service
public class PartnerQuestExchange {
    private final EngineStore store;
    private final EngineDecks decks;
    private final EngineInventory inventory;
    private final EngineItemState items;
    private final PartnerRosterService roster;
    private final PartnerIdentity identity;
    private final EngineOpponentTargets targets;
    private final EngineEquipmentChanges equipment;

    public PartnerQuestExchange(EngineStore store,@Lazy EngineDecks decks,@Lazy EngineInventory inventory,
            @Lazy EngineItemState items,@Lazy PartnerRosterService roster,@Lazy PartnerIdentity identity,
            @Lazy EngineOpponentTargets targets,@Lazy EngineEquipmentChanges equipment) {
        this.store=store; this.decks=decks; this.inventory=inventory; this.items=items;
        this.roster=roster; this.identity=identity; this.targets=targets; this.equipment=equipment;
    }

    private List<Map<String,Object>> cards(long game,long player,boolean partner) {
        if(!partner)return store.rows("SELECT i.id,i.item_id AS config_id,c.id AS card_id FROM player_item i "
                +"JOIN game_item_card c ON c.game_id=i.game_id AND c.owner_player_id=i.player_id AND c.player_item_id=i.id "
                +"AND c.id=i.item_card_id AND c.item_id=i.item_id AND c.card_status='HAND' "
                +"WHERE i.game_id=? AND i.player_id=? AND i.location='HAND' ORDER BY i.id",game,player);

        var stars=new HashMap<Long,Long>();
        for(var rule:store.configs(game,ResourceKind.PARTNER_RECRUIT,true))
            if("DEFAULT_PRESTIGE".equals(s(rule,"condition_type")))stars.put(n(rule,"partner_id"),n(rule,"cost_prestige"));
        var candidates=store.rows("SELECT p.id,p.partner_id AS config_id,c.id AS card_id FROM player_partner p "
                +"JOIN game_partner_card c ON c.game_id=p.game_id AND c.owner_player_id=p.player_id AND c.player_partner_id=p.id "
                +"AND c.id=p.partner_card_id AND c.partner_id=p.partner_id AND c.card_status='PLAYER' "
                +"WHERE p.game_id=? AND p.player_id=? AND p.status='ACTIVE' ORDER BY p.id",game,player);
        var result=new ArrayList<Map<String,Object>>();
        for(var row:candidates) {if(identity.instanceDisabled(game,player,n(row,"id")))continue;
            long partnerId=n(row,"config_id");
            if(!stars.containsKey(partnerId))continue;
            var config=store.admitted(game,ResourceKind.PARTNER,partnerId);
            if(!"NORMAL".equals(s(config,"source_deck")) || !"NORMAL".equals(s(config,"partner_type")))continue;
            var candidate=new LinkedHashMap<>(row);
            candidate.put("stars",stars.get(partnerId));
            result.add(candidate);
        }
        return result;
    }

    // 未审核：按模板说明只允许同格对手，默认声望价作为星级。两侧都复核实际归属。
    public List<Map<String,Object>> options(long game,long player) {
        long cell=n(store.player(game,player),"current_cell_id");
        var list=new ArrayList<Map<String,Object>>();
        for(var opponent:store.rows("SELECT id FROM game_player WHERE game_id=? AND id<>? AND current_cell_id=? ORDER BY id",game,player,cell)) {
            long target=n(opponent,"id");
            if(targets.reason(game,player,target)!=null)continue;
            for(boolean partner:List.of(false,true)) {
                var own=cards(game,player,partner);
                var other=cards(game,target,partner);
                for(var a:own)for(var b:other) {
                    if(partner && n(b,"stars")>n(a,"stars"))continue;
                    list.add(Map.of("targetPlayerId",target,"exchangeKind",partner?"PARTNER":"ITEM",
                            "offeredInstanceId",n(a,"id"),"requestedInstanceId",n(b,"id"),
                            "offeredConfigId",n(a,"config_id"),"requestedConfigId",n(b,"config_id")));
                }
            }
        }
        return list;
    }

    private Map<String,Object> find(long game,long player,boolean partner,long instance) {
        return cards(game,player,partner).stream().filter(row->n(row,"id")==instance)
                .findFirst().orElseThrow(()->unavailable("实卡归属或交换资格已变化"));
    }
    public Map<String,Object> perform(long game,long player,Map<String,Object> input) {
        if(!input.keySet().equals(Set.of("questInstanceId","targetPlayerId","exchangeKind","offeredInstanceId","requestedInstanceId")))
            throw unavailable("交换只接受任务实例、对手、类型及双方持有实例");
        long target=id(input,"targetPlayerId");
        targets.require(game,player,target);
        if(target==player || n(store.player(game,player),"current_cell_id")!=n(store.player(game,target),"current_cell_id"))
            throw unavailable("只能和同格对手交换");
        String kind=s(input,"exchangeKind");
        boolean partner="PARTNER".equals(kind);
        if(!partner && !"ITEM".equals(kind))throw unavailable("交换类型只支持道具或伙伴");
        var offered=find(game,player,partner,id(input,"offeredInstanceId"));
        var requested=find(game,target,partner,id(input,"requestedInstanceId"));
        if(partner && n(requested,"stars")>n(offered,"stars"))throw unavailable("不能换取更高星级的伙伴");
        var ownBefore=equipment.snapshot(game,player);
        var otherBefore=equipment.snapshot(game,target);
        detach(game,player,target,offered,partner);
        detach(game,target,player,requested,partner);
        long received=receive(game,player,requested,partner);
        long given=receive(game,target,offered,partner);
        equipment.reconcile(game,player,ownBefore,false);
        equipment.reconcile(game,target,otherBefore,false);
        items.validateHoldings(game,player);
        items.validateHoldings(game,target);
        return Map.of("targetPlayerId",target,"exchangeKind",kind,"offeredInstanceId",n(offered,"id"),
                "requestedInstanceId",n(requested,"id"),"offeredCardId",n(offered,"card_id"),"requestedCardId",n(requested,"card_id"),
                "receivedInstanceId",received,"targetReceivedInstanceId",given);
    }
    private void detach(long game,long owner,long recipient,Map<String,Object> card,boolean partner) {
        var bindings=new LinkedHashMap<String,Object>();
        bindings.put("owner_player_id",recipient);
        bindings.put(partner?"player_partner_id":"player_item_id",null);
        String sql=partner?"UPDATE player_partner SET status='EXCHANGED' WHERE game_id=? AND player_id=? AND id=? AND partner_card_id=? AND status='ACTIVE'"
                :"UPDATE player_item SET location='EXCHANGED' WHERE game_id=? AND player_id=? AND id=? AND item_card_id=? AND location='HAND'";
        store.changed(sql,game,owner,n(card,"id"),n(card,"card_id"));
        decks.lifecycle().transition(game,partner?DeckKind.PARTNER:DeckKind.ITEM,n(card,"card_id"),
                partner?"PLAYER":"HAND",partner?"OFFER":"PENDING",bindings);
    }
    private long receive(long game,long player,Map<String,Object> card,boolean partner) {
        long id=n(card,"card_id"), config=n(card,"config_id");
        if(!partner)return inventory.acquireItem(game,player,id,config,"PENDING","QUEST_EXCHANGE");
        return roster.join(game,player,Map.of("cardId",id,"partnerId",config,"grantSource","QUEST_EXCHANGE"),"REVIEW_PARTNER_GRANT");
    }
}
