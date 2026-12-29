package com.ariaplume.es.game.engine;

import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.pending.PendingQueue;
import com.ariaplume.es.game.vo.*;
import com.ariaplume.es.partner.vo.*;
import com.ariaplume.es.shop.vo.*;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 响应只适配已保存的执行结果，不扣资源、不再次抽牌或结算。
@Service
public class EngineActionViews {
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.resource.EngineItemState itemState;
    private final EngineStore store;private final EngineQueries queries;private final PendingQueue rewards;
    public EngineActionViews(EngineStore store,EngineQueries queries,PendingQueue rewards){this.store=store;this.queries=queries;this.rewards=rewards;}
    public Map<String,Object> before(long game,long player,String action,Map<String,Object> payload) {
        var state=new LinkedHashMap<String,Object>();state.put("player",store.player(game,player));
        state.put("freeRefreshes",itemState.freeRefreshes(game,player));
        if(action.equals("SHOP_BUY_ITEM") && payload.get("shelfSlotId") instanceof Number id)state.put("shelf",store.optional("SELECT * FROM shop_shelf WHERE game_id=? AND id=?",game,id.longValue()));
        if(payload.get("playerItemId") instanceof Number id)state.put("item",store.optional("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND id=?",game,player,id.longValue()));
        if(rewards.head(game)!=null)state.put("head",rewards.head(game));return state;
    }
    public void populate(GameActionResponse response,long game,long player,String action,Map<String,Object> payload,Map<String,Object> before) {
        var p=store.player(game,player);ShopBuyResultVO buy=null;ShopRefreshResultVO refresh=null;ItemUseResultVO use=null;ItemSellResultVO sell=null;PartnerOfferResultVO offer=null;PartnerRecruitResultVO recruit=null;
        if(action.equals("SHOP_BUY_ITEM") && before.get("shelf")!=null) {
            var shelf=object(before.get("shelf"));var c=store.admitted(game,ResourceKind.ITEM,n(shelf,"item_id"));
            var acquired=store.one("SELECT p.* FROM game_item_card c JOIN player_item p ON p.id=c.player_item_id AND p.game_id=c.game_id WHERE c.game_id=? AND c.owner_player_id=? AND c.id=?",game,player,n(shelf,"item_card_id"));
            var shop=queries.shop(game,player);var replacedSlot=queries.replacementShelf(game,n(object(before.get("player")),"current_cell_id"),n(shelf,"slot_no"));
            var replacement=replacedSlot==null?null:shop.getItems().stream().filter(i->i.getShelfSlotId()==n(replacedSlot,"id")).findFirst().orElse(null);
            buy=new ShopBuyResultVO(new BoughtItemVO(n(acquired,"id"),n(c,"id"),s(c,"item_name"),s(acquired,"location")),(int)n(p,"coins"),replacement);
        }
        if(action.equals("SHOP_REFRESH"))refresh=new ShopRefreshResultVO(n(before,"freeRefreshes")>0?0:2,(int)n(p,"current_social_points"),queries.shop(game,player).getItems());
        Integer saleSocialSpent=null;
        if(before.get("item") instanceof Map<?,?>) {
            var old=object(before.get("item"));var c=store.admitted(game,ResourceKind.ITEM,n(old,"item_id"));var after=store.one("SELECT * FROM player_item WHERE id=? AND game_id=?",n(old,"id"),game);
            if(action.equals("SHOP_SELL_ITEM")){
                var sale=com.ariaplume.es.game.engine.resource.EngineItemRules.sale(c);
                saleSocialSpent=sale.socialCost();
                sell=new ItemSellResultVO(n(old,"id"),n(c,"id"),s(c,"item_name"),s(c,"item_type"),s(after,"location"),sale.coins(),(int)n(p,"coins"),(int)n(p,"prestige"));
                var recorded=store.optional("SELECT result_json FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=0 AND phase='EVENT' AND effect_code=? AND status='DONE'",game,player,com.ariaplume.es.game.engine.resource.EngineItemRules.trophyKey(n(old,"id")));
                var gained=recorded==null?Map.<String,Object>of():object(recorded.get("result_json"));
                sell.setPrestigeGranted(Objects.equals(s(gained,"sourceOperationId"),com.ariaplume.es.history.service.GameOperationEventScope.current().operationId())?(int)n(gained,"prestigeGranted"):0);
            }
            else if(Set.of("PLAY_ITEM","EQUIP_ITEM","USE_ITEM","UNEQUIP_ITEM","DISCARD_ITEM").contains(action))use=new ItemUseResultVO(n(old,"id"),n(c,"id"),s(c,"item_name"),s(c,"item_type"),s(after,"location"),payload.get("replacePlayerItemId") instanceof Number id?id.longValue():null,0,(int)n(p,"current_speed_points"),0,(int)n(p,"current_social_points"),n(p,"current_cell_id"),n(p,"current_cell_id"));
        }
        if(action.equals("DRAW_PARTNER_OFFER")) {
            var head=rewards.head(game);
            if(head!=null && "PARTNER".equals(s(head,"kind")) && n(head,"player_id")==player) {
                var cards=new ArrayList<PartnerOfferCardVO>();int slot=0;
                for(var candidate:objects(head.get("candidates_json"))) {
                    var c=store.admitted(game,ResourceKind.PARTNER,n(candidate,"partnerId"));var a=store.config(game,ResourceKind.PARTNER_ATTRIBUTE,n(c,"id"));
                    cards.add(new PartnerOfferCardVO(n(candidate,"cardId"),++slot,n(c,"id"),s(c,"partner_code"),s(c,"partner_name"),s(c,"partner_type"),s(c,"description"),s(a,"attr_strength"),s(a,"attr_speed"),s(a,"attr_magic"),s(a,"attr_charm"),s(a,"attr_mind"),s(a,"attr_social"),s(c,"recruit_condition"),s(c,"skill_one"),s(c,"skill_two"),s(c,"bond_skill")));
                }
                var log=store.one("SELECT * FROM game_check_log WHERE game_id=? AND player_id=? AND source_type='PARTNER_RECRUIT' ORDER BY id DESC LIMIT 1",game,player);
                var check=new CheckLogVO((int)n(log,"dice"),s(log,"attribute_type"),(int)n(log,"attribute_value"),(int)n(log,"modifier"),(int)n(log,"final_value"),(int)n(log,"difficulty"),true);
                offer=new PartnerOfferResultVO(n(head,"source_id"),2,(int)n(p,"current_social_points"),check.getFinalValue(),cards.size(),check,cards);
            }
        }
        if(!"CHECK_ROLL_PENDING".equals(response.getResultType()) && before.get("head") instanceof Map<?,?> && !Boolean.TRUE.equals(payload.get("abandon"))) {
            var head=object(before.get("head"));
            if("PARTNER".equals(s(head,"kind")) && !"THEFT_TRANSFER".equals(s(head,"source_type")) && Set.of("RECRUIT_PARTNER","RECRUIT_PARTNER_FROM_OFFER","RESOLVE_TURN_START_EFFECT").contains(action)) {
                Object card=payload.getOrDefault("cardId",payload.get("partnerCardId"));
                if(card instanceof Number id) {
                    var acquired=store.optional("SELECT p.* FROM game_partner_card c JOIN player_partner p ON p.id=c.player_partner_id AND p.game_id=c.game_id WHERE c.game_id=? AND c.owner_player_id=? AND c.id=?",game,player,id.longValue());
                    if(acquired!=null){var c=store.admitted(game,ResourceKind.PARTNER,n(acquired,"partner_id"));recruit=new PartnerRecruitResultVO(n(acquired,"id"),n(c,"id"),s(c,"partner_name"),s(acquired,"status"),(int)n(p,"coins"),(int)n(p,"prestige"),(int)n(p,"current_social_points"),"已按所选招募条件支付",true,payload.get("dismissPlayerPartnerId") instanceof Number dismissed?dismissed.longValue():null,"伙伴待生效，将在你的回合结束收尾时生效");}
                }
            }
        }
        response.applyEngineDetails(buy,refresh,use,sell,offer,recruit);
        if(action.startsWith("SHOP_") || before.containsKey("item") || "RESOLVE_TURN_START_EFFECT".equals(action)){
            var result=new LinkedHashMap<>(itemState.view(game,player));result.put("socialAfter",n(p,"current_social_points"));result.put("coinsAfter",n(p,"coins"));
            if(saleSocialSpent!=null)result.put("socialSpent",saleSocialSpent);
            if("SHOP_REFRESH".equals(action)){result.put("socialSpent",n(before,"freeRefreshes")>0?0:2);result.put("refreshCreditsConsumed",n(before,"freeRefreshes")>0?1:0);}
            result.put("pendingRewardsCreated",store.rows("SELECT * FROM game_pending_reward WHERE game_id=? AND player_id=? AND source_operation_id=? ORDER BY queue_seq,id",game,player,com.ariaplume.es.history.service.GameOperationEventScope.current().operationId()).stream().map(r->Map.of("rewardId",n(r,"id"),"kind",s(r,"kind"),"sourceType",s(r,"source_type"),"sourceId",n(r,"source_id"),"claimCount",1)).toList());
            if("SHOP_BUY_ITEM".equals(action) && payload.containsKey("reservedItemId")){
                var reserved=store.one("SELECT * FROM player_reserved_shop_item WHERE game_id=? AND id=? AND player_id=? AND status='PURCHASED'",game,n(payload,"reservedItemId"),player);
                var acquired=store.one("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND item_card_id=? AND location='HAND' ORDER BY id DESC LIMIT 1",game,player,n(reserved,"item_card_id"));
                result.put("boughtItem",Map.of("reservedItemId",n(reserved,"id"),"playerItemId",n(acquired,"id"),"gameItemCardId",n(reserved,"item_card_id"),"itemId",n(reserved,"item_id"),"coinsSpent",n(reserved,"buy_price"),"socialSpent",1));
                var config=store.admitted(game,ResourceKind.ITEM,n(reserved,"item_id"));response.applyEngineDetails(new ShopBuyResultVO(new BoughtItemVO(n(acquired,"id"),n(config,"id"),s(config,"item_name"),"HAND"),(int)n(p,"coins"),null),refresh,use,sell,offer,recruit);
            }
            response.setItemOperation(result);
        }
    }
}
