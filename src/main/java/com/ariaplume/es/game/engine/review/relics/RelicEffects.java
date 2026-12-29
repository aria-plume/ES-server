package com.ariaplume.es.game.engine.review.relics;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.EngineFacts;
import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.action.EngineItemActions;
import com.ariaplume.es.game.engine.action.EngineItemUseEligibility;
import com.ariaplume.es.game.engine.partner.PartnerIdentity;
import com.ariaplume.es.game.engine.pending.PendingHandling;
import com.ariaplume.es.game.engine.pending.PendingParameters;
import com.ariaplume.es.game.engine.pending.PendingRequest;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.review.ReviewModule;
import com.ariaplume.es.game.engine.review.ReviewSupport;
import com.ariaplume.es.game.engine.review.boss.BossReviewService;
import com.ariaplume.es.game.engine.reward.RewardSettlementService;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 未审核：只处理专属道具的额外规则。装备位置、属性和临时禁用仍由已有装备链计算。
@Service
public class RelicEffects implements ReviewModule {
    static final String STATUS="UNREVIEWED_LOCAL";
    private static final String SOUND="USE_SOUND_SYSTEM", SALE="SELL_RELIC";
    private static final List<String> MUSICIANS=List.of("DJ_PON3","OCTAVIA");
    private static final Map<String,Integer> PRICES=Map.of("PRESTIGE",5,"COINS",15);
    private final EngineStore store;
    private final EngineFacts facts;
    private final EngineEquipmentEligibility equipment;
    private final PartnerIdentity identities;
    private final EngineItemUseEligibility eligibility;
    private final EngineItemActions items;
    private final EngineItemState state;
    private final ReviewSupport grants;
    private final RewardSettlementService rewards;
    private final BossReviewService boss;
    private final RelicBadge badge;

    public RelicEffects(EngineStore store,@Lazy EngineFacts facts,@Lazy EngineEquipmentEligibility equipment,
                        @Lazy PartnerIdentity identities,@Lazy EngineItemUseEligibility eligibility,
                        @Lazy EngineItemActions items,@Lazy EngineItemState state,@Lazy ReviewSupport grants,
                        @Lazy RewardSettlementService rewards,@Lazy BossReviewService boss,RelicBadge badge) {
        this.store=store;
        this.facts=facts;
        this.equipment=equipment;
        this.identities=identities;
        this.eligibility=eligibility;
        this.items=items;
        this.state=state;
        this.grants=grants;
        this.rewards=rewards;
        this.boss=boss;
        this.badge=badge;
    }

    @Override public String key(){return "relics";}
    @Override public Set<String> actions(){return Set.of(SOUND,SALE);}

    public int difficultyDelta(long game,long player) {
        return difficultyDelta(game,player,Set.of(),Set.of());
    }

    public int difficultyDelta(long game,long player,Set<Long> excludedItems,Set<Long> excludedPartners) {
        if (identities.partnerCount(game,player,excludedPartners)!=0) return 0;
        var active=equipment.effective(game,player,excludedItems,excludedPartners);
        return active.stream().anyMatch(i->n(i,"item_id")==1034)?-1:0;
    }

    // START 按 ReviewRuntime 的个人回合模块游标去重；恢复队首不会重新产生收入。
    @Override public void start(long game,long player) {
        var phase=store.state(game);
        if (!"START".equals(s(phase,"phase")) || n(phase,"current_player_id")!=player) return;
        for (var item:equipment.effective(game,player)) {
            if (n(item,"item_id")!=1038) continue;
            var owned=eligibility.owned(game,player,n(item,"id"));
            if (owned==null || n(owned,"item_id")!=1038)
                throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"榨汁机缺少对应实卡");
            EngineItemRules.verifyRelic(store.admitted(game,ResourceKind.ITEM,1038));
            rewards.grant(game,player,"COINS",2,"JUICER_REWARD",evidence(owned));
            return;
        }
    }

    public void offerBadge(long game,long player){badge.offer(game,player);}
    public String badgeReason(long game,long player,Map<String,Object> candidate){return badge.reason(game,player,candidate);}
    public PendingHandling resolve(PendingRequest request){return badge.resolve(request);}

    private List<Long> hand(long game,long player,long item) {
        return store.rows("""
                SELECT p.id FROM player_item p JOIN game_item_card c
                  ON c.game_id=p.game_id AND c.id=p.item_card_id AND c.item_id=p.item_id
                 AND c.owner_player_id=p.player_id AND c.player_item_id=p.id
                 WHERE p.game_id=? AND p.player_id=? AND p.item_id=?
                   AND p.location='HAND' AND c.card_status='HAND' ORDER BY p.id
                """,game,player,item).stream().map(i->n(i,"id")).toList();
    }

    @Override public Map<String,Object> view(long game,long player) {
        // 只返回本人的手牌实例和固定交易选项，不把伙伴牌堆或其他人的选择带进视图。
        return Map.of("reviewStatus",STATUS,"soundSystemIds",hand(game,player,1035),
                "relicIds",hand(game,player,1039),"saleRewards",PRICES);
    }

    private record Offer(String reason,List<Long> partnerIds) {
        Offer(String reason){this(reason,List.of());}
    }

    private Offer offer(long game,long player,String action) {
        if (!actions().contains(action)) return new Offer("未知调查道具行动");
        boolean sell=SALE.equals(action);
        if (hand(game,player,sell?1039:1035).isEmpty()) return new Offer(sell?"手中没有文物":"手中没有碟机与音响系统");
        var p=store.player(game,player);
        var cell=store.config(game,ResourceKind.CELL,n(p,"current_cell_id"));
        if (sell) {
            if (!tag(cell,"SHOP")) return new Offer("当前位置不是商店");
            if (n(p,"current_social_points")<1) return new Offer("出售需要1社交点");
            return new Offer(boss.actionBlock(game,player,"SHOP_SELL_ITEM"));
        }
        if (!tag(cell,"PARTNER_SUMMON")) return new Offer("需到伙伴招募处提交");
        var ids=new ArrayList<Long>();
        var partners=store.configs(game,ResourceKind.PARTNER,true);
        for (String code:MUSICIANS) {
            var config=partners.stream().filter(c->code.equals(s(c,"partner_code")) && "NORMAL".equals(s(c,"source_deck")))
                    .findFirst().orElse(null);
            if (config==null) continue;
            long id=n(config,"id");
            // 同局待生效也算在场；不能取走别人的待选、预留、弃牌或偷窃转移中的卡。
            if (store.optional("""
                    SELECT c.id FROM game_partner_card c
                     WHERE c.game_id=? AND c.partner_id=? AND c.card_status='DECK'
                       AND c.owner_player_id IS NULL AND c.player_partner_id IS NULL AND c.offer_id IS NULL
                       AND c.deck_position IS NOT NULL AND NOT EXISTS (
                         SELECT 1 FROM player_partner p WHERE p.game_id=c.game_id AND p.partner_id=c.partner_id
                           AND p.status IN('PENDING_ACTIVE','ACTIVE'))
                    """,game,id)!=null) ids.add(id);
        }
        return ids.isEmpty()?new Offer("没有可取得的对应伙伴实卡"):new Offer(null,ids);
    }

    @Override public String reason(long game,long player,String action){return offer(game,player,action).reason();}

    @Override public Map<String,Object> execute(long game,long player,String action,Map<String,Object> payload) {
        boolean sell=SALE.equals(action);
        if (!actions().contains(action) || !payload.keySet().equals(sell?Set.of("playerItemId","reward"):Set.of("playerItemId")))
            throw new BusinessException(ErrorCode.PARAM_INVALID,"请按调查道具行动提交本人实例及规定的选项");
        long instance=PendingParameters.positive(payload,"playerItemId");
        var owned=eligibility.owned(game,player,instance);
        if (owned==null || !"HAND".equals(s(owned,"location")) || n(owned,"item_id")!=(sell?1039:1035))
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"该调查手牌不属于本人或已不可用");
        EngineItemRules.verifyRelic(store.admitted(game,ResourceKind.ITEM,n(owned,"item_id")));
        var plan=offer(game,player,action);
        if (plan.reason()!=null) throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,plan.reason());
        String message;
        if (sell) {
            if (!(payload.get("reward") instanceof String resource) || !PRICES.containsKey(resource))
                throw new BusinessException(ErrorCode.PARAM_INVALID,"出售文物必须选择 PRESTIGE 或 COINS");
            var details=new LinkedHashMap<>(evidence(owned));
            details.put("choice",resource);
            facts.resource(game,player,"SOCIAL",-1,"SHOP_SELL",details);
            items.change(game,player,owned,"DISCARD","ITEM_SOLD");
            rewards.grant(game,player,resource,PRICES.get(resource),"RELIC_SALE_REWARD",details);
            message="文物已出售："+("COINS".equals(resource)?"金币":"声望")+"结算完成";
        } else {
            items.change(game,player,owned,"DISCARD","ITEM_USED");
            for (long id:plan.partnerIds()) grants.grantPartner(game,player,id,SOUND);
            message="碟机与音响系统已提交，伙伴实卡已发放或进入领取队列";
        }
        state.validateHoldings(game,player);
        return Map.of("reviewStatus",STATUS,"message",message);
    }

    private static Map<String,Object> evidence(Map<String,Object> item) {
        return Map.of("reviewStatus",STATUS,"playerItemId",n(item,"id"),"gameItemCardId",n(item,"item_card_id"),
                "itemId",n(item,"item_id"));
    }
}
