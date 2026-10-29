package com.ariaplume.es.quest.service.impl;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.mapper.GameCheckLogMapper;
import com.ariaplume.es.game.entity.GameCheckLog;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.quest.event.QuestActionEvents;
import com.ariaplume.es.quest.service.result.QuestActionChange;
import com.ariaplume.es.quest.service.result.QuestRewardContext;
import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.service.QuestDuelActionService;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.service.result.QuestDuelActionResult;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.rule.check.GameCheckService;
import com.ariaplume.es.rule.check.constant.CheckConstants;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.rule.check.vo.GameCheckResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;

@Service
public class QuestDuelActionServiceImpl implements QuestDuelActionService {

    private static final int DUEL_DIFFICULTY = 0;
    private static final int DUEL_EXTRA_MODIFIER = 0;
    private static final int PRESTIGE_STEAL_AMOUNT = 2;

    private final CharacterConfigMapper characterConfigMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final PlayerQuestMapper playerQuestMapper;
    private final GameCheckService gameCheckService;
    private final QuestTriggerService questTriggerService;
    private final GameSessionMapper gameSessionMapper;
    private final GameCheckLogMapper gameCheckLogMapper;

    public QuestDuelActionServiceImpl(CharacterConfigMapper characterConfigMapper,
                                      GamePlayerMapper gamePlayerMapper,
                                      PlayerQuestMapper playerQuestMapper,
                                      GameCheckService gameCheckService,
                                      QuestTriggerService questTriggerService,
                                      GameSessionMapper gameSessionMapper,
                                      GameCheckLogMapper gameCheckLogMapper) {
        this.characterConfigMapper = characterConfigMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.playerQuestMapper = playerQuestMapper;
        this.gameCheckService = gameCheckService;
        this.questTriggerService = questTriggerService;
        this.gameSessionMapper = gameSessionMapper;
        this.gameCheckLogMapper = gameCheckLogMapper;
    }

    @Override
    @Transactional
    public QuestDuelActionResult duel(Long gameId,
                                      GamePlayer gamePlayer,
                                      Long stateVersion,
                                      Map<String, Object> payload) {
        Long questId = resolveOptionalLong(payload, "questId");
        PlayerQuestDetail questDetail = playerQuestMapper.selectInProgressDetailByTriggerType(
                gameId,
                gamePlayer.getId(),
                QuestTriggerTypes.QUEST_DUEL,
                questId
        );
        if (questDetail == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no accepted duel quest");
        }

        Long targetPlayerId = resolveRequiredLong(payload, "targetPlayerId");
        GamePlayer targetPlayer = validateTargetPlayer(gameId, gamePlayer, targetPlayerId);
        String attackerAttribute = resolveRequiredAttribute(payload, "attributeType");
        String defenderAttribute = resolveRequiredAttribute(payload, "targetAttributeType");
        gamePlayer = requireLatestPlayer(gameId, gamePlayer.getId());
        int socialBeforeDuel = consumeFullSocial(gamePlayer);
        var session = gameSessionMapper.selectById(gameId);
        List<QuestActionChange> changes = new ArrayList<>();
        QuestActionEvents.resource(changes, gamePlayer, questDetail, "QUEST_DUEL_PAYMENT",
                "SOCIAL", socialBeforeDuel, safeInt(gamePlayer.getCurrentSocialPoints()));
        QuestActionEvents.record(session, gamePlayer, stateVersion, changes, gamePlayerMapper);
        changes.clear();

        GameCheckResult attackerCheck = gameCheckService.performCheck(new GameCheckCommand(
                gameId,
                gamePlayer.getId(),
                gamePlayer.getInitialCharacterId(),
                gamePlayer.getCurrentCellId(),
                stateVersion,
                CheckConstants.CHECK_SOURCE_QUEST_DUEL_ATTACK,
                attackerAttribute,
                DUEL_DIFFICULTY,
                DUEL_EXTRA_MODIFIER
        ));
        GameCheckLog attackerLog = requireCheckLog(gameId, gamePlayer.getId(), stateVersion,
                CheckConstants.CHECK_SOURCE_QUEST_DUEL_ATTACK, attackerCheck.getCheckLog());
        GameCheckResult defenderCheck = gameCheckService.performCheck(new GameCheckCommand(
                gameId,
                targetPlayer.getId(),
                targetPlayer.getInitialCharacterId(),
                targetPlayer.getCurrentCellId(),
                stateVersion,
                CheckConstants.CHECK_SOURCE_QUEST_DUEL_DEFENSE,
                defenderAttribute,
                DUEL_DIFFICULTY,
                DUEL_EXTRA_MODIFIER
        ));
        GameCheckLog defenderLog = requireCheckLog(gameId, targetPlayer.getId(), stateVersion,
                CheckConstants.CHECK_SOURCE_QUEST_DUEL_DEFENSE, defenderCheck.getCheckLog());

        boolean success = attackerCheck.getCheckLog().getFinalValue() > defenderCheck.getCheckLog().getFinalValue();
        // 两次同步判定可能已经发奖，转移和后续结算只读取锁内最新资源。
        gamePlayer = requireLatestPlayer(gameId, gamePlayer.getId());
        targetPlayer = requireLatestPlayer(gameId, targetPlayer.getId());
        int attackerPrestigeAfter = safeInt(gamePlayer.getPrestige());
        int defenderPrestigeAfter = safeInt(targetPlayer.getPrestige());
        int stolenPrestige = 0;
        QuestTriggerResult questTriggerResult = new QuestTriggerResult(
                safeInt(gamePlayer.getCoins()),
                attackerPrestigeAfter,
                Collections.emptyList(),
                Collections.emptyList()
        );
        if (success) {
            stolenPrestige = Math.min(PRESTIGE_STEAL_AMOUNT, defenderPrestigeAfter);
            attackerPrestigeAfter += stolenPrestige;
            defenderPrestigeAfter -= stolenPrestige;
            if (stolenPrestige > 0) {
                if (gamePlayerMapper.updatePrestige(gamePlayer.getId(), attackerPrestigeAfter) != 1
                        || gamePlayerMapper.updatePrestige(targetPlayer.getId(), defenderPrestigeAfter) != 1) {
                    throw new IllegalStateException("任务决斗声望转移写入失败");
                }
                QuestActionEvents.resource(changes, gamePlayer, questDetail, "QUEST_DUEL_TRANSFER", "PRESTIGE",
                        safeInt(gamePlayer.getPrestige()), attackerPrestigeAfter);
                QuestActionEvents.resource(changes, targetPlayer, questDetail, "QUEST_DUEL_TRANSFER", "PRESTIGE",
                        safeInt(targetPlayer.getPrestige()), defenderPrestigeAfter);
            }
        }
        var data = QuestActionEvents.source(questDetail, "QUEST_DUEL");
        data.put("attackerPlayerId", gamePlayer.getId()); data.put("defenderPlayerId", targetPlayerId);
        data.put("attackerCheckLogId", attackerLog.getId()); data.put("defenderCheckLogId", defenderLog.getId());
        data.put("attackerAttribute", attackerLog.getAttributeType()); data.put("defenderAttribute", defenderLog.getAttributeType());
        data.put("attackerFinalValue", attackerLog.getFinalValue()); data.put("defenderFinalValue", defenderLog.getFinalValue());
        data.put("stolenPrestige", stolenPrestige);
        data.put("resultType", success ? "SUCCESS" : attackerLog.getFinalValue().equals(defenderLog.getFinalValue()) ? "DRAW" : "FAILURE");
        changes.add(new QuestActionChange(GameEventTypes.QUEST_DUEL_RESOLVED, gamePlayer.getId(),
                "PLAYER_QUEST", questDetail.getPlayerQuestId(), questDetail.getQuestCode(), questDetail.getQuestName(),
                "PLAYER", targetPlayerId, null, "DUEL_RESULT", null, data));
        QuestActionEvents.record(session, gamePlayer, stateVersion, changes, gamePlayerMapper);

        if (success) {
            GamePlayer rewardBasePlayer = requireLatestPlayer(gameId, gamePlayer.getId());
            questTriggerResult = questTriggerService.triggerQuest(
                    gameId,
                    rewardBasePlayer,
                    questDetail.getQuestId(),
                    QuestTriggerTypes.QUEST_DUEL,
                    safeInt(rewardBasePlayer.getCoins()),
                    safeInt(rewardBasePlayer.getPrestige()),
                    safeInt(rewardBasePlayer.getCurrentSocialPoints()),
                    stateVersion,
                    new QuestRewardContext((Integer) null).withConditionSocialPoints(socialBeforeDuel)
            );
        }

        String message = success
                ? "Player " + gamePlayer.getId() + " won quest duel against player " + targetPlayerId
                + " and took " + stolenPrestige + " prestige"
                : "Player " + gamePlayer.getId() + " did not win quest duel against player " + targetPlayerId;
        return new QuestDuelActionResult(
                questTriggerResult,
                attackerCheck.getCheckLog(),
                defenderCheck.getCheckLog(),
                success,
                stolenPrestige,
                success ? attackerPrestigeAfter : null,
                success ? defenderPrestigeAfter : null,
                targetPlayerId,
                message
        );
    }

    private int consumeFullSocial(GamePlayer gamePlayer) {
        CharacterConfig characterConfig = characterConfigMapper.selectById(gamePlayer.getInitialCharacterId());
        if (characterConfig == null) {
            throw new BusinessException(ErrorCode.CHARACTER_NOT_FOUND);
        }
        int maxSocial = characterConfig.getAttrSocial() == null ? 0 : characterConfig.getAttrSocial();
        int currentSocial = gamePlayer.getCurrentSocialPoints() == null ? 0 : gamePlayer.getCurrentSocialPoints();
        if (currentSocial != maxSocial) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "social points must be full");
        }
        if (currentSocial != 0 && gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), 0) != 1) {
            throw new IllegalStateException("任务决斗社交支付写入失败");
        }
        gamePlayer.setCurrentSocialPoints(requireLatestPlayer(gamePlayer.getGameId(), gamePlayer.getId()).getCurrentSocialPoints());
        return currentSocial;
    }

    private GamePlayer requireLatestPlayer(Long gameId, Long playerId) {
        GamePlayer player = gamePlayerMapper.selectById(playerId);
        if (player == null || !gameId.equals(player.getGameId())) throw new IllegalStateException("任务决斗玩家状态缺失");
        return player;
    }

    private GameCheckLog requireCheckLog(Long gameId, Long playerId, Long version, String source, CheckLogVO result) {
        // 对局锁内按本次版本及双方独立判定来源定位，不使用全局最近日志或日志文本。
        GameCheckLog log = gameCheckLogMapper.selectLatestByContext(gameId, playerId, version, source);
        if (log == null || log.getId() == null || !result.getFinalValue().equals(log.getFinalValue())
                || !result.getAttributeType().equals(log.getAttributeType())) {
            throw new IllegalStateException("任务决斗最终判定记录未落库或不一致");
        }
        return log;
    }

    private GamePlayer validateTargetPlayer(Long gameId, GamePlayer gamePlayer, Long targetPlayerId) {
        if (gamePlayer.getId().equals(targetPlayerId)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "target player cannot be self");
        }
        GamePlayer targetPlayer = gamePlayerMapper.selectById(targetPlayerId);
        if (targetPlayer == null
                || !gameId.equals(targetPlayer.getGameId())
                || !gamePlayer.getCurrentCellId().equals(targetPlayer.getCurrentCellId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target player is not on the same cell");
        }
        return targetPlayer;
    }

    private String resolveRequiredAttribute(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, key + " is required");
        }
        Object rawValue = payload.get(key);
        if (rawValue == null || rawValue.toString().isBlank()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, key + " is required");
        }
        String attribute = rawValue.toString().trim().toUpperCase();
        if (!isSupportedAttribute(attribute)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid attribute type");
        }
        return attribute;
    }

    private boolean isSupportedAttribute(String attribute) {
        return "STRENGTH".equals(attribute)
                || "SPEED".equals(attribute)
                || "SOCIAL".equals(attribute)
                || "MAGIC".equals(attribute)
                || "CHARM".equals(attribute)
                || "MIND".equals(attribute);
    }

    private Long resolveRequiredLong(Map<String, Object> payload, String key) {
        Long value = resolveOptionalLong(payload, key);
        if (value == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, key + " is required");
        }
        return value;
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
                return Long.valueOf(text);
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be a number");
            }
        }
        return null;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
