package com.ariaplume.es.quest.service.impl;

import com.ariaplume.es.boss.entity.BossConfig;
import com.ariaplume.es.boss.mapper.BossConfigMapper;
import com.ariaplume.es.boss.mapper.GameBossMapper;
import com.ariaplume.es.boss.service.BossRuntimeService;
import com.ariaplume.es.boss.vo.GameBossVO;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.quest.event.QuestActionEvents;
import com.ariaplume.es.quest.service.result.QuestActionChange;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.mapper.QuestConfigMapper;
import com.ariaplume.es.quest.service.QuestReleaseBossActionService;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.service.result.QuestReleaseBossActionResult;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.rule.condition.ConditionCheckResult;
import com.ariaplume.es.rule.condition.ConditionChecker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class QuestReleaseBossActionServiceImpl implements QuestReleaseBossActionService {

    private final BossConfigMapper bossConfigMapper;
    private final GameBossMapper gameBossMapper;
    private final BossRuntimeService bossRuntimeService;
    private final GamePlayerMapper gamePlayerMapper;
    private final PlayerQuestMapper playerQuestMapper;
    private final QuestConfigMapper questConfigMapper;
    private final ConditionChecker conditionChecker;
    private final QuestTriggerService questTriggerService;

    public QuestReleaseBossActionServiceImpl(BossConfigMapper bossConfigMapper,
                                             GameBossMapper gameBossMapper,
                                             BossRuntimeService bossRuntimeService,
                                             GamePlayerMapper gamePlayerMapper,
                                             PlayerQuestMapper playerQuestMapper,
                                             QuestConfigMapper questConfigMapper,
                                             ConditionChecker conditionChecker,
                                             QuestTriggerService questTriggerService) {
        this.bossConfigMapper = bossConfigMapper;
        this.gameBossMapper = gameBossMapper;
        this.bossRuntimeService = bossRuntimeService;
        this.gamePlayerMapper = gamePlayerMapper;
        this.playerQuestMapper = playerQuestMapper;
        this.questConfigMapper = questConfigMapper;
        this.conditionChecker = conditionChecker;
        this.questTriggerService = questTriggerService;
    }

    @Override
    @Transactional
    public QuestReleaseBossActionResult releaseBoss(GameSession gameSession,
                                                    GamePlayer gamePlayer,
                                                    Long stateVersion,
                                                    Map<String, Object> payload) {
        Long questId = resolveOptionalLong(payload, "questId");
        PlayerQuestDetail questDetail = playerQuestMapper.selectInProgressDetailByTriggerType(
                gameSession.getId(),
                gamePlayer.getId(),
                QuestTriggerTypes.RELEASE_BOSS,
                questId
        );
        if (questDetail == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no accepted boss release quest");
        }
        validateQuestConditions(gamePlayer, questDetail);

        Long bossId = resolveBossId(gameSession.getId(), payload);
        List<String> effectLogs = new ArrayList<>();
        var release = bossRuntimeService.releaseBossResult(
                gameSession,
                gamePlayer,
                bossId,
                null,
                effectLogs
        );
        if (release == null || release.boss() == null) throw new IllegalStateException("任务释放反派缺少权威结果");
        GameBossVO releasedBoss = release.boss();
        if (release.created()) {
            var data = QuestActionEvents.source(questDetail, "QUEST_RELEASE_BOSS");
            data.put("gameBossId", releasedBoss.getGameBossId()); data.put("bossId", releasedBoss.getBossId());
            data.put("releasedByPlayerId", releasedBoss.getReleasedByPlayerId());
            data.put("status", releasedBoss.getStatus());
            QuestActionEvents.record(gameSession, gamePlayer, stateVersion, List.of(new QuestActionChange(
                    GameEventTypes.QUEST_BOSS_RELEASED, releasedBoss.getReleasedByPlayerId(),
                    "PLAYER_QUEST", questDetail.getPlayerQuestId(), questDetail.getQuestCode(), questDetail.getQuestName(),
                    "BOSS", releasedBoss.getGameBossId(), releasedBoss.getBossCode(), "BOSS_RELEASE", 1, data)), gamePlayerMapper);
        }

        GamePlayer latestPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        if (latestPlayer == null) throw new IllegalStateException("任务释放反派后玩家状态缺失");
        GamePlayer rewardBasePlayer = latestPlayer;
        QuestTriggerResult questTriggerResult = questTriggerService.triggerQuest(
                gameSession.getId(),
                rewardBasePlayer,
                questDetail.getQuestId(),
                QuestTriggerTypes.RELEASE_BOSS,
                safeInt(rewardBasePlayer.getCoins()),
                safeInt(rewardBasePlayer.getPrestige()),
                safeInt(rewardBasePlayer.getCurrentSocialPoints()),
                stateVersion
        );

        String bossName = releasedBoss == null ? "boss" : releasedBoss.getBossName();
        return new QuestReleaseBossActionResult(
                questTriggerResult,
                releasedBoss,
                effectLogs,
                "Player " + gamePlayer.getId() + " released boss " + bossName + " for quest: " + questDetail.getQuestName()
        );
    }

    private void validateQuestConditions(GamePlayer gamePlayer, PlayerQuestDetail questDetail) {
        QuestConfig questConfig = questConfigMapper.selectById(questDetail.getQuestId());
        ConditionCheckResult result = conditionChecker.checkQuest(
                gamePlayer,
                questConfig,
                gamePlayer.getCurrentSocialPoints()
        );
        if (!result.isPassed()) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, result.getReason());
        }
    }

    private Long resolveBossId(Long gameId, Map<String, Object> payload) {
        Long requestedBossId = resolveOptionalLong(payload, "bossId");
        if (requestedBossId != null) {
            BossConfig bossConfig = bossConfigMapper.selectById(requestedBossId);
            if (bossConfig == null || !Integer.valueOf(1).equals(bossConfig.getEnabled())) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "boss is not available");
            }
            if (gameBossMapper.selectByGameAndBoss(gameId, requestedBossId) != null) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "boss is already released");
            }
            return requestedBossId;
        }

        BossConfig randomBossConfig = bossConfigMapper.selectRandomUnreleasedForGame(gameId);
        if (randomBossConfig != null) {
            return randomBossConfig.getId();
        }
        throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no unreleased boss is available");
    }

    private Long resolveOptionalLong(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            return null;
        }
        Object rawValue = payload.get(key);
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Long.valueOf(text.trim());
            } catch (NumberFormatException exception) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be a number");
            }
        }
        return null;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
