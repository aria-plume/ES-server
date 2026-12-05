package com.ariaplume.es.history.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.item.service.result.ItemCardChange;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.quest.vo.QuestUpdateVO;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

// 同步调用链共享原操作身份和序号；临时缓冲不是持久化状态，事务结束前必须发布。
public final class GameOperationEventScope implements AutoCloseable {
    private static final ThreadLocal<GameOperationEventScope> CURRENT = new ThreadLocal<>();
    private final GameOperationEventScope previous;
    private final Long gameId;
    private final String operationId;
    private final String actionType;
    private final String origin;
    private final Long actorUserId;
    private int sequence;
    private final ArrayDeque<DeferredEvent> deferredEvents = new ArrayDeque<>();
    private java.util.Set<Long> excludedQuestsDuringDispatch = java.util.Set.of();
    private final List<QuestUpdateVO> questUpdates = new ArrayList<>();
    private final List<String> logs = new ArrayList<>();
    private final List<DeckDraw> deckDraws = new ArrayList<>();
    private record CreatedReward(long playerId,long rewardId) { }
    private final List<CreatedReward> createdRewards = new ArrayList<>();
    public void recordCreatedReward(long playerId,long rewardId){createdRewards.add(new CreatedReward(playerId,rewardId));}
    public List<Long> createdRewardIds(long playerId){return createdRewards.stream().filter(r->r.playerId()==playerId).map(CreatedReward::rewardId).toList();}
    private Long publicFlowPlayer;
    private String publicFlowId;
    public void bindPublicFlow(long playerId,String flowId){publicFlowPlayer=playerId;publicFlowId=flowId;}
    public String publicFlowId(long playerId){return Objects.equals(publicFlowPlayer,playerId)?publicFlowId:null;}
    private record DeckDraw(long playerId,com.ariaplume.es.game.vo.DeckDrawResultVO result) { }
    public void collectDeckDraw(long playerId,com.ariaplume.es.game.vo.DeckDrawResultVO result){deckDraws.add(new DeckDraw(playerId,result));}
    public List<com.ariaplume.es.game.vo.DeckDrawResultVO> deckDraws(long playerId){return deckDraws.stream().filter(d->d.playerId()==playerId).map(DeckDraw::result).toList();}

    private GameOperationEventScope(Long gameId, String operationId, String actionType,
                                     String origin, Long actorUserId) {
        this.previous = CURRENT.get();
        this.gameId = gameId;
        this.operationId = operationId;
        this.actionType = actionType;
        this.origin = origin;
        this.actorUserId = actorUserId;
        CURRENT.set(this);
    }

    public static GameOperationEventScope open(Long gameId, String operationId, String actionType,
                                               String origin, Long actorUserId) {
        return new GameOperationEventScope(gameId, operationId, actionType, origin, actorUserId);
    }

    public static GameOperationEventScope current() { return CURRENT.get(); }
    public boolean matches(Long gameId, String operationId) {
        return Objects.equals(this.gameId, gameId) && Objects.equals(this.operationId, operationId);
    }
    public int nextSequence() { return ++sequence; }
    public Long actorUserId() { return actorUserId; }
    public String operationId() { return operationId; }
    public String actionType() { return actionType; }
    public String origin() { return origin; }
    public List<QuestUpdateVO> questUpdates() { return List.copyOf(questUpdates); }
    public List<String> logs() { return List.copyOf(logs); }
    public DeferredEvent pollEvent() { return deferredEvents.poll(); }
    public boolean hasDeferredEvents() { return !deferredEvents.isEmpty(); }

    public void markQuestAccepted(Long instanceId) {
        // 缓冲中更早发生的事实不能倒算给随后自动接取的新任务。
        for (var event : deferredEvents) event.excludedQuestIds().add(instanceId);
    }

    public boolean excludesQuest(Long instanceId) { return excludedQuestsDuringDispatch.contains(instanceId); }

    public void dispatch(DeferredEvent event, Runnable publish) {
        var previousExclusions = excludedQuestsDuringDispatch;
        excludedQuestsDuringDispatch = event.excludedQuestIds();
        try { publish.run(); } finally { excludedQuestsDuringDispatch = previousExclusions; }
    }

    public static void recordEvent(GameSession session, GamePlayer player,
                                   StructuredGameEventService.EventDraft draft) {
        GameOperationEventScope scope = current();
        if (scope == null || session == null || !scope.matches(session.getId(), draft.operationId())) {
            throw new IllegalStateException("任务事件缺少原操作上下文");
        }
        scope.deferredEvents.add(new DeferredEvent(session, player, draft, new java.util.HashSet<>()));
    }

    public void collect(QuestTriggerResult result) {
        if (result == null) return;
        questUpdates.addAll(result.getQuestUpdates());
        logs.addAll(result.getLogs());
    }

    public void collect(GamePlayer affectedPlayer, QuestTriggerResult result) {
        if (result == null) return;
        // 双方仍各自权威结算；行动响应的任务列表只属于请求者，不能冒用其身份展示对手任务。
        if (affectedPlayer != null && !Objects.equals(actorUserId, affectedPlayer.getUserId())) {
            logs.addAll(result.getLogs());
            return;
        }
        collect(result);
    }

    public static void recordItemRewards(GameSession session, GamePlayer player, Long playerQuestId,
                                          String questCode, Long version, List<ItemCardChange> changes) {
        GameOperationEventScope scope = current();
        if (changes == null || changes.isEmpty()) return;
        if (scope == null || !Objects.equals(scope.gameId, session.getId())) {
            throw new IllegalStateException("任务赠送道具缺少原操作事件上下文");
        }
        for (ItemCardChange change : changes) {
            com.ariaplume.es.quest.event.QuestOperationEvents.item(
                    session, player, playerQuestId, questCode, version, change);
        }
    }

    public record DeferredEvent(GameSession session, GamePlayer player,
                                StructuredGameEventService.EventDraft draft,
                                java.util.Set<Long> excludedQuestIds) { }

    @Override
    public void close() {
        deferredEvents.clear();
        deckDraws.clear();
        excludedQuestsDuringDispatch = java.util.Set.of();
        if (previous == null) CURRENT.remove(); else CURRENT.set(previous);
    }
}
