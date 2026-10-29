package com.ariaplume.es.quest.service;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.mapper.QuestConfigMapper;
import com.ariaplume.es.quest.service.result.QuestRewardContext;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.game.vo.CheckLogVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** 074 的一次最终判定结算；不走整张任务完成的奖励与清理流程。 */
@Service
public class ContinuousQuestSettlementService {
    public static final String QUEST_CODE = "OFFICIAL_QUEST_074";
    private final PlayerQuestMapper quests;
    private final QuestConfigMapper configs;
    private final GamePlayerMapper players;
    private final QuestRewardService rewards;
    private final QuestTerminationService termination;
    private final StructuredGameEventService events;

    public ContinuousQuestSettlementService(PlayerQuestMapper quests, QuestConfigMapper configs,
            GamePlayerMapper players, QuestRewardService rewards, QuestTerminationService termination,
            StructuredGameEventService events) {
        this.quests = quests;
        this.configs = configs;
        this.players = players;
        this.rewards = rewards;
        this.termination = termination;
        this.events = events;
    }

    public boolean supports(Long questId) {
        var config = configs.selectById(questId);
        return config != null && QUEST_CODE.equals(config.getQuestCode());
    }

    @Transactional
    public QuestTriggerResult settle(GameSession session, PendingGameCheck check, CheckLogVO result,
                                     String operationId, String origin) {
        if (!"WAITING_ROLL".equals(check.getStatus()) || check.getQuestResolution() != null) {
            throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        }
        PlayerQuestDetail quest = quests.selectInProgressDetailById(check.getPlayerQuestId());
        var owned = quests.selectByGamePlayerAndQuest(check.getGameId(), check.getPlayerId(), check.getQuestId());
        if (quest == null || !QUEST_CODE.equals(quest.getQuestCode())
                || owned == null || !check.getPlayerQuestId().equals(owned.getId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "持续任务已不处于进行中");
        }
        GamePlayer player = players.selectById(check.getPlayerId());
        int coins = value(player.getCoins());
        int prestige = value(player.getPrestige());
        int progress = value(quest.getProgress());
        int rewardCoins = 0;
        int rewardPrestige = 0;
        String status = "IN_PROGRESS";
        List<String> logs = new ArrayList<>();
        if (Boolean.TRUE.equals(result.getSuccess())) {
            var reward = rewards.applySpecialRewards(session, player, configs.selectById(check.getQuestId()),
                    QuestRewardContext.fromCheckLog(result, check.getRewardChoice()));
            rewardCoins = reward.getRewardCoins();
            rewardPrestige = reward.getRewardPrestige();
            coins += rewardCoins;
            prestige += rewardPrestige;
            progress++;
            requireUpdated(quests.updateProgressAndStatus(quest.getPlayerQuestId(), progress, status));
            requireUpdated(players.updateCoinsPrestigeAndSocialPoints(player.getId(), coins, prestige, check.getRemainingSocial()));
            check.setQuestResolution("SUCCESS_REWARDED");
            logs.add("照顾天角宝宝判定成功，获得" + (rewardPrestige > 0 ? rewardPrestige + "声望" : rewardCoins + "金币") + "，任务继续保留。");
            if (rewardCoins != 0) publish(session, player, check, operationId, origin, 3,
                    GameEventTypes.COINS_GAINED, "COINS", rewardCoins, check.getQuestResolution());
            if (rewardPrestige != 0) publish(session, player, check, operationId, origin, 3,
                    GameEventTypes.PRESTIGE_GAINED, "PRESTIGE", rewardPrestige, check.getQuestResolution());
            publish(session, player, check, operationId, origin, 4,
                    GameEventTypes.QUEST_CONTINUOUS_REWARDED, "QUEST_SUCCESS_COUNT", 1, check.getQuestResolution());
        } else if (Boolean.TRUE.equals(check.getContinueOnFailure()) && coins >= 2) {
            coins -= 2;
            requireUpdated(players.updateCoins(player.getId(), coins));
            check.setQuestResolution("FAILURE_RETAINED");
            publish(session, player, check, operationId, origin, 3,
                    GameEventTypes.COINS_SPENT, "COINS", -2, check.getQuestResolution());
            publish(session, player, check, operationId, origin, 4,
                    GameEventTypes.QUEST_RETAINED, "QUEST_RETENTION_COUNT", 1, check.getQuestResolution());
            logs.add("照顾天角宝宝判定失败，支付2金币保留任务。");
        } else {
            status = "TERMINATED";
            check.setQuestResolution("FAILURE_TERMINATED");
            termination.terminate(session.getId(), player, quest, 0, 0, "FAILED", operationId,
                    check.getStateVersion(), origin,
                    new QuestTerminationService.TerminationContext(check.getActionType(), 3, check.getId()));
            logs.add("照顾天角宝宝判定失败，任务终止并进入弃牌堆，未扣声望。");
        }
        check.setSettlementOperationId(operationId);
        QuestUpdateVO update = new QuestUpdateVO(quest.getPlayerQuestId(), quest.getQuestId(), quest.getQuestName(),
                progress, quest.getTargetCount(), status, rewardCoins, rewardPrestige);
        return new QuestTriggerResult(coins, prestige, List.of(update), logs);
    }

    private void publish(GameSession session, GamePlayer player, PendingGameCheck check, String operationId,
            String origin, int sequence, String eventType, String changeType, int amount, String resolution) {
        events.publish(session, player, new StructuredGameEventService.EventDraft(operationId, check.getActionType(),
                eventType, origin, sequence, "PLAYER_QUEST", check.getPlayerQuestId(), QUEST_CODE, "照顾天角宝宝",
                "CHECK", check.getId(), check.getRewardChoice(), "SUCCESS",
                changeType, amount, resolution, check.getStateVersion()));
    }

    private void requireUpdated(int count) {
        if (count != 1) throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT, "持续任务状态或资源更新失败");
    }

    private int value(Integer value) { return value == null ? 0 : value; }
}
