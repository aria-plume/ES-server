package com.ariaplume.es.quest.event;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import com.ariaplume.es.quest.service.result.QuestRewardContext;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.ArrayList;
import java.util.Collections;

@Service
public class QuestGameEventDispatcherImpl implements QuestGameEventDispatcher {
    private final QuestEventObjectiveMapper objectiveMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final MapCellMapper mapCellMapper;
    private final QuestTriggerService questTriggerService;

    public QuestGameEventDispatcherImpl(QuestEventObjectiveMapper objectiveMapper,
                                        GamePlayerMapper gamePlayerMapper,
                                        MapCellMapper mapCellMapper,
                                        QuestTriggerService questTriggerService) {
        this.objectiveMapper = objectiveMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.mapCellMapper = mapCellMapper;
        this.questTriggerService = questTriggerService;
    }

    @Override
    public QuestTriggerResult dispatch(GameEventLog event) {
        // 判定维护取消仅供审计，不是行为目标或最终判定，不能发奖或推进任务。
        // 生命周期、支付结果、公共候选及所有权转移仅审计，原权威触发入口不能被目标配置重复推进。
        if ((GameEventTypes.CHECK_SUCCESS.equals(event.getEventType())
                && "INVESTIGATION".equals(event.getObjectCode()))
                || GameEventTypes.CHECK_CANCELLED.equals(event.getEventType())
                || GameEventTypes.QUEST_ACCEPTED.equals(event.getEventType())
                || GameEventTypes.QUEST_COMPLETED.equals(event.getEventType())
                || GameEventTypes.QUEST_RESOURCE_PAID.equals(event.getEventType())
                || GameEventTypes.QUEST_DUEL_RESOLVED.equals(event.getEventType())
                || GameEventTypes.QUEST_BOSS_RELEASED.equals(event.getEventType())
                || GameEventTypes.INVESTIGATION_SUCCESS.equals(event.getEventType())
                || GameEventTypes.INVESTIGATION_FAILED.equals(event.getEventType())
                || GameEventTypes.INVESTIGATION_CARD_DRAWN.equals(event.getEventType())
                || GameEventTypes.INVESTIGATION_CARD_RESOLVED.equals(event.getEventType())
                || GameEventTypes.INVESTIGATION_CARD_DISCARDED.equals(event.getEventType())
                || GameEventTypes.INVESTIGATION_BOSS_RELEASED.equals(event.getEventType())
                || GameEventTypes.QUEST_OFFER_REMOVED.equals(event.getEventType())
                || GameEventTypes.QUEST_OFFER_REVEALED.equals(event.getEventType())
                || GameEventTypes.QUEST_OFFER_DISCARDED.equals(event.getEventType())
                || GameEventTypes.QUEST_OFFERS_REFRESHED.equals(event.getEventType())
                || GameEventTypes.ITEM_TRANSFERRED.equals(event.getEventType())
                || GameEventTypes.PARTNER_TRANSFERRED.equals(event.getEventType())) return emptyResult(null);
        if (event.getPlayerId() == null) {
            return emptyResult(null);
        }
        validatePilotConfiguration(event);
        List<QuestEventObjective> objectives = objectiveMapper.selectActiveObjectives(
                event.getGameId(), event.getPlayerId(), event.getEventType()
        );
        GamePlayer latestPlayer = gamePlayerMapper.selectById(event.getPlayerId());
        int coinsAfter = latestPlayer == null || latestPlayer.getCoins() == null ? 0 : latestPlayer.getCoins();
        int prestigeAfter = latestPlayer == null || latestPlayer.getPrestige() == null ? 0 : latestPlayer.getPrestige();
        List<QuestUpdateVO> updates = new ArrayList<>();
        List<String> logs = new ArrayList<>();
        for (QuestEventObjective objective : objectives) {
            var scope = com.ariaplume.es.history.service.GameOperationEventScope.current();
            if (scope != null && scope.excludesQuest(objective.getPlayerQuestId())) continue;
            if (!matches(event, objective)) {
                continue;
            }
            if (objectiveMapper.insertConsumptionIgnore(
                    event.getId(), objective.getPlayerQuestId(), objective.getObjectiveId()) != 1) {
                continue;
            }
            objectiveMapper.insertProgressIgnore(objective.getPlayerQuestId(), objective.getObjectiveId());
            int incrementAmount = event.getChangeAmount() == null
                    ? 1 : Math.max(1, Math.abs(event.getChangeAmount()));
            objectiveMapper.incrementProgress(
                    objective.getPlayerQuestId(), objective.getObjectiveId(), objective.getTargetCount(), incrementAmount
            );
            GamePlayer player = gamePlayerMapper.selectById(event.getPlayerId());
            Integer progressAmount = event.getChangeAmount() == null
                    ? null : Math.abs(event.getChangeAmount());
            QuestTriggerResult result = questTriggerService.triggerQuest(
                    event.getGameId(), player, objective.getQuestId(), objective.getTriggerType(),
                    player.getCoins(), player.getPrestige(), player.getCurrentSocialPoints(), event.getStateVersion(),
                    progressAmount == null ? null : new QuestRewardContext(progressAmount)
            );
            coinsAfter = result.getCoinsAfter();
            prestigeAfter = result.getPrestigeAfter();
            updates.addAll(result.getQuestUpdates());
            logs.addAll(result.getLogs());
        }
        return new QuestTriggerResult(coinsAfter, prestigeAfter, updates, logs);
    }

    private void validatePilotConfiguration(GameEventLog event) {
        if (GameEventTypes.WORK_RESOLVED.equals(event.getEventType())) {
            requirePilotConfig(event, "OFFICIAL_QUEST_050", GameEventTypes.WORK_RESOLVED,
                    1, "SUCCESS", "WEATHER_FACTORY", null, null, 1);
        } else if (GameEventTypes.QUEST_ITEM_SUBMITTED.equals(event.getEventType())
                && "OFFICIAL_QUEST_023".equals(event.getTargetCode())) {
            requirePilotConfig(event, "OFFICIAL_QUEST_023", GameEventTypes.QUEST_ITEM_SUBMITTED,
                    1, "SUCCESS", "STATION", "ITEM_CATEGORY", "FOOD", 1);
        } else if (GameEventTypes.COINS_SPENT.equals(event.getEventType())
                && "SHOP_ITEM".equals(event.getObjectType())) {
            requirePilotConfig(event, "OFFICIAL_QUEST_052", GameEventTypes.COINS_SPENT,
                    1, "SUCCESS", "CRYSTAL_MARKET", "SHOP_ITEM", null, 5);
        }
    }

    private void requirePilotConfig(GameEventLog event,
                                    String questCode,
                                    String eventType,
                                    Integer objectiveNo,
                                    String resultType,
                                    String cellTag,
                                    String objectType,
                                    String objectCode,
                                    Integer targetCount) {
        if (objectiveMapper.countActiveQuestByCode(event.getGameId(), event.getPlayerId(), questCode) <= 0) {
            return;
        }
        if (objectiveMapper.countExactEnabledConfig(
                questCode, objectiveNo, eventType, resultType, cellTag, objectType, objectCode, targetCount) != 1) {
            throw new BusinessException(ErrorCode.QUEST_EVENT_CONFIG_MISSING,
                    questCode + " 的事件目标配置缺失或不正确");
        }
    }

    private QuestTriggerResult emptyResult(GamePlayer player) {
        return new QuestTriggerResult(
                player == null || player.getCoins() == null ? 0 : player.getCoins(),
                player == null || player.getPrestige() == null ? 0 : player.getPrestige(),
                Collections.emptyList(), Collections.emptyList());
    }

    private boolean matches(GameEventLog event, QuestEventObjective objective) {
        if (hasText(objective.getRequiredResultType())
                && !objective.getRequiredResultType().equalsIgnoreCase(event.getResultType())) {
            return false;
        }
        if (hasText(objective.getRequiredObjectType())
                && !objective.getRequiredObjectType().equalsIgnoreCase(event.getObjectType())) {
            return false;
        }
        if (hasText(objective.getRequiredObjectCode())
                && !objective.getRequiredObjectCode().equalsIgnoreCase(event.getObjectCode())) {
            return false;
        }
        if (hasText(objective.getRequiredCellTag())) {
            GamePlayer currentPlayer = gamePlayerMapper.selectById(event.getPlayerId());
            MapCell currentCell = currentPlayer == null ? null : mapCellMapper.selectById(currentPlayer.getCurrentCellId());
            return hasTag(currentCell, objective.getRequiredCellTag());
        }
        return true;
    }

    private boolean hasTag(MapCell cell, String expected) {
        if (cell == null || !hasText(cell.getInteractionTags())) {
            return false;
        }
        for (String tag : cell.getInteractionTags().split(",")) {
            if (expected.equalsIgnoreCase(tag.trim())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
