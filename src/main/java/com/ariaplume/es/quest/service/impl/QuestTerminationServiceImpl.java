package com.ariaplume.es.quest.service.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.mapper.QuestConfigMapper;
import com.ariaplume.es.quest.service.QuestTerminationService;
import org.springframework.stereotype.Service;

@Service
public class QuestTerminationServiceImpl implements QuestTerminationService {

    private final PlayerQuestMapper playerQuestMapper;
    private final QuestConfigMapper questConfigMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final StructuredGameEventService structuredEventService;
    private final GameSessionMapper gameSessionMapper;

    public QuestTerminationServiceImpl(PlayerQuestMapper playerQuestMapper,
                                       QuestConfigMapper questConfigMapper,
                                       GamePlayerMapper gamePlayerMapper,
                                       StructuredGameEventService structuredEventService,
                                       GameSessionMapper gameSessionMapper) {
        this.playerQuestMapper = playerQuestMapper;
        this.questConfigMapper = questConfigMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.structuredEventService = structuredEventService;
        this.gameSessionMapper = gameSessionMapper;
    }

    @Override
    public void terminate(Long gameId,
                          GamePlayer gamePlayer,
                          PlayerQuestDetail quest,
                          int prestigeCost,
                          int coinReward,
                          String reason,
                          String operationId,
                          Long stateVersion,
                          String origin) {
        terminate(gameId, gamePlayer, quest, prestigeCost, coinReward, reason, operationId, stateVersion, origin,
                new TerminationContext(GameConstants.ACTION_TYPE_ABANDON_QUEST, 1, null));
    }

    @Override
    public void terminate(Long gameId, GamePlayer gamePlayer, PlayerQuestDetail quest, int prestigeCost,
                          int coinReward, String reason, String operationId, Long stateVersion, String origin,
                          TerminationContext context) {
        PlayerQuestDetail current = playerQuestMapper.selectInProgressDetailById(quest.getPlayerQuestId());
        if (current == null || !current.getPlayerQuestId().equals(quest.getPlayerQuestId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "任务已不处于进行中");
        }
        GamePlayer latest = gamePlayerMapper.selectById(gamePlayer.getId());
        GamePlayer resourcePlayer = latest == null ? gamePlayer : latest;
        int prestige = resourcePlayer.getPrestige() == null ? 0 : resourcePlayer.getPrestige();
        int coins = resourcePlayer.getCoins() == null ? 0 : resourcePlayer.getCoins();
        if (prestige < prestigeCost) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "声望不足");
        }
        if (prestigeCost > 0) {
            requireWrite(gamePlayerMapper.updatePrestige(gamePlayer.getId(), prestige - prestigeCost));
        }
        if (coinReward > 0) {
            requireWrite(gamePlayerMapper.updateCoins(gamePlayer.getId(), coins + coinReward));
        }
        int affected = playerQuestMapper.updateProgressAndStatus(
                quest.getPlayerQuestId(), quest.getProgress(), "TERMINATED");
        if (affected != 1) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "任务终止失败");
        }
        questConfigMapper.insertQuestDiscardIgnore(gameId, quest.getQuestId(), reason);
        var scope = com.ariaplume.es.history.service.GameOperationEventScope.current();
        if (scope != null) {
            operationId = scope.operationId();
            origin = scope.origin();
            context = new TerminationContext(scope.actionType(), context.firstSequence(), context.checkId());
        }
        // 先终止任务再发布费用/奖励，防止分发重新推进仍在进行中的同一实例。
        if (prestigeCost > 0) {
            structuredEventService.publish(gameSessionMapper.selectById(gameId), gamePlayer,
                    new StructuredGameEventService.EventDraft(operationId, context.actionType(),
                            GameEventTypes.PRESTIGE_SPENT, origin, context.firstSequence(),
                            "PLAYER_QUEST", quest.getPlayerQuestId(), quest.getQuestCode(), quest.getQuestName(),
                            "QUEST", quest.getQuestId(), quest.getQuestCode(), "SUCCESS",
                            "PRESTIGE", -prestigeCost, reason, stateVersion));
        }
        if (coinReward > 0) {
            structuredEventService.publish(gameSessionMapper.selectById(gameId), gamePlayer,
                    new StructuredGameEventService.EventDraft(operationId, context.actionType(),
                            GameEventTypes.COINS_GAINED, origin, context.firstSequence(),
                            "PLAYER_QUEST", quest.getPlayerQuestId(), quest.getQuestCode(), quest.getQuestName(),
                            "QUEST", quest.getQuestId(), quest.getQuestCode(), "SUCCESS",
                            "COINS", coinReward, reason, stateVersion));
        }
        String eventType = prestigeCost > 0 ? GameEventTypes.QUEST_ABANDONED : GameEventTypes.QUEST_TERMINATED;
        structuredEventService.publish(gameSessionMapper.selectById(gameId), gamePlayer,
                new StructuredGameEventService.EventDraft(
                        operationId, context.actionType(), eventType, origin,
                        context.checkId() == null ? context.firstSequence() + 1 : context.firstSequence(),
                        "QUEST", quest.getQuestId(), quest.getQuestCode(), quest.getQuestName(),
                        "PLAYER_QUEST", quest.getPlayerQuestId(), quest.getQuestCode(), "SUCCESS",
                        "QUEST_STATUS", null, context.checkId() == null ? reason : reason + ";checkId=" + context.checkId(), stateVersion));
        if (scope != null && coinReward > 0) {
            GamePlayer finalPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
            scope.collect(new com.ariaplume.es.quest.vo.QuestTriggerResult(finalPlayer.getCoins(), finalPlayer.getPrestige(),
                    java.util.List.of(new com.ariaplume.es.quest.vo.QuestUpdateVO(quest.getPlayerQuestId(), quest.getQuestId(),
                            quest.getQuestName(), quest.getProgress(), quest.getTargetCount(), "TERMINATED", coinReward, 0)),
                    java.util.List.of("任务失败终止，获得" + coinReward + "金币。")));
        }
    }

    private void requireWrite(int affected) {
        if (affected != 1) throw new IllegalStateException("任务终止资源写入失败");
    }
}
