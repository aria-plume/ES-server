package com.ariaplume.es.game.engine.review.relics;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.EngineFacts;
import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.action.EngineItemUseEligibility;
import com.ariaplume.es.game.engine.pending.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.review.boss.BossReviewService;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.publicoperation.GamePublicOperations;
import com.ariaplume.es.map.service.MapCellBlockService;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// UNREVIEWED_LOCAL：圣徽是跨格移动，不要求道路相邻；保留公共地图、临时封锁和反派封锁。
@Service
class RelicBadge {
    private static final String SOURCE="RELIC_BADGE";
    private final EngineStore store;
    private final EngineFacts facts;
    private final EngineEquipmentEligibility equipment;
    private final EngineItemUseEligibility eligibility;
    private final PendingQueue queue;
    private final GameSessionMapper sessions;
    private final GamePlayerMapper players;
    private final MapCellBlockService blocks;
    private final BossReviewService boss;
    private final GamePublicOperations operations;

    RelicBadge(EngineStore store,@Lazy EngineFacts facts,@Lazy EngineEquipmentEligibility equipment,
               @Lazy EngineItemUseEligibility eligibility,@Lazy PendingQueue queue,GameSessionMapper sessions,
               GamePlayerMapper players,MapCellBlockService blocks,@Lazy BossReviewService boss,
               @Lazy GamePublicOperations operations) {
        this.store=store;
        this.facts=facts;
        this.equipment=equipment;
        this.eligibility=eligibility;
        this.queue=queue;
        this.sessions=sessions;
        this.players=players;
        this.blocks=blocks;
        this.boss=boss;
        this.operations=operations;
    }

    private boolean ready(long game,long player) {
        var state=store.state(game);
        return "START".equals(s(state,"phase")) && n(state,"current_player_id")==player
                && s(state,"paused_reason")==null && n(store.player(game,player),"current_speed_points")>0
                && boss.actionBlock(game,player,"MOVE_ONE_STEP")==null;
    }

    void offer(long game,long player) {
        var badge=equipment.effective(game,player).stream().filter(i->n(i,"item_id")==1033).findFirst().orElse(null);
        if (badge==null || !ready(game,player)) return;
        long instance=n(badge,"id");
        var owned=eligibility.owned(game,player,instance);
        if (owned==null || n(owned,"item_id")!=1033)
            throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"圣徽缺少对应实卡");
        EngineItemRules.verifyRelic(store.admitted(game,ResourceKind.ITEM,1033));
        long from=n(store.player(game,player),"current_cell_id"), turn=n(store.clock(game,player),"personal_turn_no");
        var session=sessions.selectById(game);
        var owner=players.selectById(player);
        var choices=new ArrayList<Map<String,Object>>();
        for (var cell:store.configs(game,ResourceKind.CELL,true)) {
            long target=n(cell,"id");
            if (target<=0 || target==from || blocks.isCellBlockedForPlayer(session,owner,target)
                    || boss.blocks(game,player,target)) continue;
            choices.add(Map.of("cardId",target,"targetCellId",target,"fromCellId",from,
                    "playerItemId",instance,"gameItemCardId",n(owned,"item_card_id"),
                    "personalTurnNo",turn,"reviewStatus",RelicEffects.STATUS));
        }
        if (!choices.isEmpty()) queue.enqueue(game,player,"OPTIONAL",SOURCE,instance,choices);
    }

    String reason(long game,long player,Map<String,Object> candidate) {
        if (!ready(game,player) || n(store.clock(game,player),"personal_turn_no")!=n(candidate,"personalTurnNo"))
            return "当前无法发动圣徽";
        long instance=n(candidate,"playerItemId"), target=n(candidate,"targetCellId");
        var owned=eligibility.owned(game,player,instance);
        if (owned==null || n(owned,"item_id")!=1033 || n(owned,"item_card_id")!=n(candidate,"gameItemCardId")
                || !equipment.active(game,player,instance)) return "圣徽已失效";
        long from=n(store.player(game,player),"current_cell_id");
        if (from!=n(candidate,"fromCellId") || from==target || target!=n(candidate,"cardId")
                || store.configs(game,ResourceKind.CELL,true).stream().noneMatch(c->n(c,"id")==target))
            return "圣徽目标格或起点已变化";
        if (blocks.isCellBlockedForPlayer(sessions.selectById(game),players.selectById(player),target)
                || boss.blocks(game,player,target)) return "圣徽目标格已封锁";
        return null;
    }

    PendingHandling resolve(PendingRequest r) {
        if (!SOURCE.equals(r.source()) || !"OPTIONAL".equals(r.kind()) || n(r.head(),"player_id")!=r.player()
                || PendingParameters.positive(r.payload(),"rewardId")!=r.id())
            throw new BusinessException(ErrorCode.GAME_REWARD_NOT_HEAD);
        var payload=r.payload();
        if (!Set.of("cardId","rewardId","abandon").containsAll(payload.keySet())
                || payload.containsKey("abandon") && !(payload.get("abandon") instanceof Boolean)
                || r.abandon() && payload.containsKey("cardId"))
            throw new BusinessException(ErrorCode.PARAM_INVALID,"圣徽只可选择候选目标或放弃");
        if (!r.abandon()) {
            var card=r.card();
            if (card==null || n(card,"playerItemId")!=n(r.head(),"source_id")
                    || PendingParameters.positive(payload,"cardId")!=n(card,"cardId"))
                throw new BusinessException(ErrorCode.GAME_REWARD_TARGET_INVALID);
            String invalid=reason(r.game(),r.player(),card);
            if (invalid!=null) throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,invalid);
            move(r,card);
        }
        return new PendingHandling(null,new PendingResult(r.abandon()?"ABANDONED":"CLAIMED",true,null,null),
                List.of(()->{
                    operations.reward(r.game(),r.player(),r.id(),r.kind(),r.abandon()?null:r.card(),r.abandon(),null);
                    facts.event(r.game(),r.player(),r.abandon()?"REWARD_ABANDONED":"REWARD_CLAIMED",
                            "REWARD",r.id(),r.kind(),r.abandon()?null:n(r.card(),"cardId"),"SUCCESS","REWARD_STATUS",null,
                            Map.of("source",SOURCE,"playerItemId",n(r.head(),"source_id"),"reviewStatus",RelicEffects.STATUS));
                }));
    }

    private void move(PendingRequest r,Map<String,Object> card) {
        long game=r.game(),player=r.player(),from=n(card,"fromCellId"),target=n(card,"targetCellId");
        int cost=Math.toIntExact(n(store.player(game,player),"current_speed_points"));
        var details=new LinkedHashMap<>(card);
        details.put("source",SOURCE);
        details.put("rewardId",r.id());
        details.put("costSpeed",cost);
        facts.resource(game,player,"SPEED",-cost,SOURCE,details);
        // 离开记录保留原格；停留任务及到达技能仍只消费 position 生成的权威到达事实。
        facts.event(game,player,"LEAVE_CELL","CELL",from,"CELL",from,"SUCCESS","POSITION",null,details);
        if (!facts.position(game,player,target,SOURCE,details))
            throw new BusinessException(ErrorCode.GAME_REWARD_TARGET_INVALID);
    }
}
