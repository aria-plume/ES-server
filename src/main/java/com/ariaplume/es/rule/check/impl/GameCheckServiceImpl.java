package com.ariaplume.es.rule.check.impl;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.character.service.result.CharacterCheckModifierResult;
import com.ariaplume.es.boss.constant.DiscordChaosEffectIds;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.entity.GameMapEffectState;
import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.effect.mapper.GameMapEffectStateMapper;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.entity.GameCheckLog;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GameCheckLogMapper;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.item.effect.check.ItemCheckModifierResult;
import com.ariaplume.es.item.effect.check.ItemCheckModifierService;
import com.ariaplume.es.map.service.MapDistanceService;
import com.ariaplume.es.partner.constant.PartnerSkillEffectIds;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import com.ariaplume.es.partner.service.PartnerCheckModifierService;
import com.ariaplume.es.quest.constant.QuestRewardEffectIds;
import com.ariaplume.es.quest.constant.QuestLifecycleEffectIds;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import com.ariaplume.es.rule.check.GameCheckService;
import com.ariaplume.es.rule.check.constant.CheckConstants;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.rule.check.event.GameCheckCompletedEvent;
import com.ariaplume.es.rule.check.vo.GameCheckResult;
import com.ariaplume.es.rule.check.vo.GameCheckAttemptResult;
import com.ariaplume.es.rule.check.vo.GameCheckPreparation;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.List;

@Service
public class GameCheckServiceImpl implements GameCheckService {

    private static final int CHECK_MODIFIER_NONE = 0;
    private static final String EFFECT_THUNDERCLOUD_CHECK_DIFFICULTY_MARKER = "THUNDERCLOUD_PLACE_CHECK_DIFFICULTY_MARKER";
    private static final String EFFECT_SWEETIE_FREE_REROLL_USED_PREFIX = "SWEETIE_FREE_REROLL_USED_TURN_";
    private static final String EFFECT_SWEETIE_PAID_REROLL_USED_PREFIX = "SWEETIE_PAID_REROLL_USED_TURN_";

    private final SecureRandom secureRandom = new SecureRandom();
    private final CharacterConfigMapper characterConfigMapper;
    private final GameCheckLogMapper gameCheckLogMapper;
    private final GameSessionMapper gameSessionMapper;
    private final GameMapEffectStateMapper gameMapEffectStateMapper;
    private final MapDistanceService mapDistanceService;
    private final ItemCheckModifierService itemCheckModifierService;
    private final PartnerCheckModifierService partnerCheckModifierService;
    private final CharacterSkillService characterSkillService;
    private final TeamAttributeService teamAttributeService;
    private final PlayerEffectStateMapper playerEffectStateMapper;
    private final PartnerSkillMapper partnerSkillMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final ApplicationEventPublisher eventPublisher;

    public GameCheckServiceImpl(CharacterConfigMapper characterConfigMapper,
                                GameCheckLogMapper gameCheckLogMapper,
                                GameSessionMapper gameSessionMapper,
                                GameMapEffectStateMapper gameMapEffectStateMapper,
                                MapDistanceService mapDistanceService,
                                ItemCheckModifierService itemCheckModifierService,
                                PartnerCheckModifierService partnerCheckModifierService,
                                CharacterSkillService characterSkillService,
                                TeamAttributeService teamAttributeService,
                                PlayerEffectStateMapper playerEffectStateMapper,
                                PartnerSkillMapper partnerSkillMapper,
                                GamePlayerMapper gamePlayerMapper,
                                ApplicationEventPublisher eventPublisher) {
        this.characterConfigMapper = characterConfigMapper;
        this.gameCheckLogMapper = gameCheckLogMapper;
        this.gameSessionMapper = gameSessionMapper;
        this.gameMapEffectStateMapper = gameMapEffectStateMapper;
        this.mapDistanceService = mapDistanceService;
        this.itemCheckModifierService = itemCheckModifierService;
        this.partnerCheckModifierService = partnerCheckModifierService;
        this.characterSkillService = characterSkillService;
        this.teamAttributeService = teamAttributeService;
        this.playerEffectStateMapper = playerEffectStateMapper;
        this.partnerSkillMapper = partnerSkillMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public GameCheckResult performCheck(GameCheckCommand command) {
        GameCheckPreparation preparation = prepareCheck(command);
        GameCheckAttemptResult attempt = submitPreparedRoll(
                command,
                preparation,
                secureRandom.nextInt(6) + 1
        );
        while (!attempt.finalResult()) {
            attempt = submitPreparedRoll(command, preparation, secureRandom.nextInt(6) + 1);
        }
        return new GameCheckResult(attempt.checkLog(), attempt.resultType());
    }

    @Override
    public GameCheckPreparation prepareCheck(GameCheckCommand command) {
        CharacterConfig characterConfig = characterConfigMapper.selectById(command.getCharacterId());

        if (characterConfig == null) {
            throw new BusinessException(ErrorCode.CHARACTER_NOT_FOUND);
        }

        String attributeType = partnerCheckModifierService.resolveAndConsumeAttributeOverride(command);
        if (attributeType == null) {
            attributeType = command.getAttributeType();
        }
        GameCheckCommand effectiveCommand = new GameCheckCommand(
                command.getGameId(),
                command.getPlayerId(),
                command.getCharacterId(),
                command.getCurrentCellId(),
                command.getStateVersion(),
                command.getSourceType(),
                attributeType,
                command.getDifficulty(),
                command.getExtraModifier()
        ).withSweetiePaidRerollIfNeeded(command.getSweetiePaidRerollIfNeeded());
        int attributeValue = teamAttributeService.resolveBestAttribute(
                command.getGameId(),
                command.getPlayerId(),
                command.getCharacterId(),
                attributeType
        );
        ItemCheckModifierResult itemModifiers = itemCheckModifierService.resolveModifiers(effectiveCommand, characterConfig);
        CharacterCheckModifierResult characterModifiers = characterSkillService.resolveAndConsumeCheckModifier(effectiveCommand);
        int difficulty = normalizeDifficulty(command.getDifficulty())
                + resolveMapDifficultyModifier(effectiveCommand)
                + itemModifiers.getDifficultyModifier()
                + partnerCheckModifierService.resolveDifficultyModifier(effectiveCommand)
                + resolvePlayerEffectDifficultyModifier(effectiveCommand);
        int modifier = itemModifiers.getAttributeModifier()
                + characterModifiers.getValueModifier()
                + normalizeModifier(command.getExtraModifier());
        return new GameCheckPreparation(
                attributeType,
                attributeValue,
                modifier,
                difficulty,
                characterModifiers.getDiceOverride()
        );
    }

    @Override
    public GameCheckAttemptResult submitPreparedRoll(GameCheckCommand command,
                                                     GameCheckPreparation preparation,
                                                     int submittedDice) {
        if (submittedDice < 1 || submittedDice > 6) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "dice must be between 1 and 6");
        }
        CheckLogVO checkLogView = rollCheck(
                preparation.attributeType(),
                preparation.attributeValue(),
                preparation.modifier(),
                preparation.difficulty(),
                preparation.diceOverride() == null ? submittedDice : preparation.diceOverride()
        );
        if (!Boolean.TRUE.equals(checkLogView.getSuccess()) && canUseSweetieFreeReroll(command)) {
            markSweetieFreeRerollUsed(command);
            return new GameCheckAttemptResult(checkLogView, "WAITING_REROLL", "FREE_REROLL", false);
        }
        if (!Boolean.TRUE.equals(checkLogView.getSuccess()) && canUseSweetiePaidReroll(command)) {
            spendSweetiePaidRerollCost(command);
            markSweetiePaidRerollUsed(command);
            return new GameCheckAttemptResult(checkLogView, "WAITING_REROLL", "PAID_REROLL", false);
        }
        String resultType = Boolean.TRUE.equals(checkLogView.getSuccess())
                ? CheckConstants.RESULT_TYPE_CHECK_SUCCESS
                : CheckConstants.RESULT_TYPE_CHECK_FAIL;

        expireTriggeredMapEffects(command, checkLogView.getDice());
        insertCheckLog(command, checkLogView, resultType);
        eventPublisher.publishEvent(new GameCheckCompletedEvent(
                command.getGameId(),
                command.getPlayerId(),
                command.getStateVersion(),
                command.getSourceType(),
                checkLogView
        ));
        return new GameCheckAttemptResult(checkLogView, resultType, null, true);
    }

    private CheckLogVO rollCheck(String attributeType,
                                 int attributeValue,
                                 int modifier,
                                 int difficulty,
                                 Integer diceValue) {
        int dice = diceValue == null ? secureRandom.nextInt(6) + 1 : diceValue;
        return com.ariaplume.es.rule.check.CheckArithmetic.resolve(attributeType, attributeValue, modifier, difficulty, dice);
    }

    private Integer normalizeDifficulty(Integer difficulty) {
        return difficulty == null ? 0 : difficulty;
    }

    private Integer normalizeModifier(Integer modifier) {
        return modifier == null ? CHECK_MODIFIER_NONE : modifier;
    }

    private int resolveMapDifficultyModifier(GameCheckCommand command) {
        int modifier = 0;
        for (GameMapEffectState effect : selectAffectingThundercloudEffects(command)) {
            modifier += effect.getDifficultyModifier() == null ? 0 : effect.getDifficultyModifier();
        }
        for (GameMapEffectState effect : selectAffectingQuestInvestigationEffects(command)) {
            modifier += effect.getDifficultyModifier() == null ? 0 : effect.getDifficultyModifier();
        }
        return modifier;
    }

    private int resolvePlayerEffectDifficultyModifier(GameCheckCommand command) {
        int modifier = 0;
        if (!playerEffectStateMapper.selectActiveByTargetAndEffect(
                command.getGameId(),
                command.getPlayerId(),
                DiscordChaosEffectIds.CHECK_DIFFICULTY_PLUS_2
        ).isEmpty()) {
            modifier += 2;
        }
        if (!playerEffectStateMapper.selectActiveByTargetAndEffect(
                command.getGameId(),
                command.getPlayerId(),
                DiscordChaosEffectIds.FLUTTERSHY_CHECK_DIFFICULTY_MINUS_2
        ).isEmpty()) {
            modifier -= 2;
        }
        if (!playerEffectStateMapper.selectActiveByTargetAndEffect(
                command.getGameId(),
                command.getPlayerId(),
                QuestLifecycleEffectIds.BOTTLED_ANGER_MIND_MINUS_2_CHECK_DIFFICULTY_PLUS_1
        ).isEmpty()) {
            modifier += 1;
        }
        if (!playerEffectStateMapper.selectActiveByTargetAndEffect(
                command.getGameId(),
                command.getPlayerId(),
                QuestLifecycleEffectIds.WINTER_WRAP_UP_CHECK_DIFFICULTY_PLUS_1
        ).isEmpty()) {
            modifier += 1;
        }
        return modifier;
    }

    private boolean canUseSweetieFreeReroll(GameCheckCommand command) {
        if (!hasSweetieRerollSkill(command)) {
            return false;
        }
        String usedEffectId = sweetieFreeUsedEffectId(command);
        return playerEffectStateMapper.countActiveByTargetAndEffect(
                command.getGameId(),
                command.getPlayerId(),
                usedEffectId
        ) <= 0;
    }

    private boolean canUseSweetiePaidReroll(GameCheckCommand command) {
        if (!Boolean.TRUE.equals(command.getSweetiePaidRerollIfNeeded())) {
            return false;
        }
        if (!hasSweetieRerollSkill(command)) {
            return false;
        }
        if (playerEffectStateMapper.countActiveByTargetAndEffect(
                command.getGameId(),
                command.getPlayerId(),
                sweetiePaidUsedEffectId(command)
        ) > 0) {
            return false;
        }
        GamePlayer latestPlayer = gamePlayerMapper.selectById(command.getPlayerId());
        return latestPlayer != null
                && latestPlayer.getCurrentSocialPoints() != null
                && latestPlayer.getCurrentSocialPoints() >= 1;
    }

    private boolean hasSweetieRerollSkill(GameCheckCommand command) {
        return partnerSkillMapper.countActivePlayerEffect(
                command.getGameId(),
                command.getPlayerId(),
                PartnerSkillEffectIds.SWEETIE_BELLE_FREE_REROLL_ON_FAILED_CHECK
        ) > 0;
    }

    private void spendSweetiePaidRerollCost(GameCheckCommand command) {
        GamePlayer latestPlayer = gamePlayerMapper.selectById(command.getPlayerId());
        if (latestPlayer == null || latestPlayer.getCurrentSocialPoints() == null
                || latestPlayer.getCurrentSocialPoints() < 1) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "Sweetie Belle reroll requires 1 social point");
        }
        int before = latestPlayer.getCurrentSocialPoints();
        int rows = gamePlayerMapper.updateSocialPoints(command.getPlayerId(), before - 1);
        if (CheckConstants.CHECK_SOURCE_INVESTIGATION.equals(command.getSourceType())
                && com.ariaplume.es.investigation.action.InvestigationOperationEvents.active()) {
            if (rows != 1) throw new IllegalStateException("调查付费重掷费用写入失败");
            com.ariaplume.es.investigation.action.InvestigationOperationEvents.resource(
                    gameSessionMapper.selectById(command.getGameId()), latestPlayer, "SOCIAL", before, before - 1,
                    "INVESTIGATION_PAID_REROLL", null);
        }
    }

    private void markSweetieFreeRerollUsed(GameCheckCommand command) {
        markSweetieRerollUsed(command, sweetieFreeUsedEffectId(command));
    }

    private void markSweetiePaidRerollUsed(GameCheckCommand command) {
        markSweetieRerollUsed(command, sweetiePaidUsedEffectId(command));
    }

    private void markSweetieRerollUsed(GameCheckCommand command, String effectId) {
        GameSession gameSession = gameSessionMapper.selectById(command.getGameId());
        Long currentTurnSeq = gameSession == null ? command.getStateVersion() : gameSession.getCurrentTurnSeq();
        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(command.getGameId());
        effectState.setSourcePlayerId(command.getPlayerId());
        effectState.setTargetPlayerId(command.getPlayerId());
        effectState.setSpecialEffectId(effectId);
        effectState.setStatus("ACTIVE");
        effectState.setStartRound(gameSession == null ? 1 : gameSession.getCurrentRound());
        effectState.setStartTurnSeq(safeTurnSeq(currentTurnSeq));
        effectState.setExpireTurnSeq(safeTurnSeq(currentTurnSeq));
        effectState.setRemainingTriggerCount(1);
        playerEffectStateMapper.insert(effectState);
    }

    private String sweetieFreeUsedEffectId(GameCheckCommand command) {
        return sweetieUsedEffectId(command, EFFECT_SWEETIE_FREE_REROLL_USED_PREFIX);
    }

    private String sweetiePaidUsedEffectId(GameCheckCommand command) {
        return sweetieUsedEffectId(command, EFFECT_SWEETIE_PAID_REROLL_USED_PREFIX);
    }

    private String sweetieUsedEffectId(GameCheckCommand command, String prefix) {
        GameSession gameSession = gameSessionMapper.selectById(command.getGameId());
        Long turnSeq = gameSession == null ? command.getStateVersion() : gameSession.getCurrentTurnSeq();
        return prefix + safeTurnSeq(turnSeq);
    }

    private long safeTurnSeq(Long turnSeq) {
        return turnSeq == null || turnSeq < 1 ? 1L : turnSeq;
    }

    private void expireTriggeredMapEffects(GameCheckCommand command, int dice) {
        if (dice != 1 && dice != 6) {
            return;
        }

        List<GameMapEffectState> effects = selectAffectingThundercloudEffects(command);
        for (GameMapEffectState effect : effects) {
            gameMapEffectStateMapper.expireById(effect.getId());
        }
    }

    private List<GameMapEffectState> selectAffectingThundercloudEffects(GameCheckCommand command) {
        if (command.getCurrentCellId() == null) {
            return List.of();
        }

        GameSession gameSession = gameSessionMapper.selectById(command.getGameId());
        if (gameSession == null || gameSession.getMapConfigId() == null) {
            return List.of();
        }

        List<GameMapEffectState> effects = gameMapEffectStateMapper.selectActiveByGameAndEffect(
                command.getGameId(),
                EFFECT_THUNDERCLOUD_CHECK_DIFFICULTY_MARKER
        );
        return effects.stream()
                .filter(effect -> !command.getPlayerId().equals(effect.getSourcePlayerId()))
                .filter(effect -> isInMapEffectRange(gameSession, command, effect))
                .toList();
    }

    private List<GameMapEffectState> selectAffectingQuestInvestigationEffects(GameCheckCommand command) {
        if (!CheckConstants.CHECK_SOURCE_INVESTIGATION.equals(command.getSourceType())
                || command.getCurrentCellId() == null) {
            return List.of();
        }

        GameSession gameSession = gameSessionMapper.selectById(command.getGameId());
        if (gameSession == null || gameSession.getMapConfigId() == null) {
            return List.of();
        }

        return gameMapEffectStateMapper.selectActiveByGame(command.getGameId()).stream()
                .filter(effect -> isQuestInvestigationDifficultyEffect(effect.getSpecialEffectId()))
                .filter(effect -> isInMapEffectRange(gameSession, command, effect))
                .toList();
    }

    private boolean isQuestInvestigationDifficultyEffect(String effectId) {
        return QuestRewardEffectIds.CELL_INVESTIGATION_DIFFICULTY_MINUS_2.equals(effectId)
                || QuestRewardEffectIds.CELL_INVESTIGATION_DIFFICULTY_MINUS_3.equals(effectId)
                || QuestRewardEffectIds.CELL_INVESTIGATION_DIFFICULTY_MINUS_4.equals(effectId);
    }

    private boolean isInMapEffectRange(GameSession gameSession,
                                       GameCheckCommand command,
                                       GameMapEffectState effect) {
        int range = effect.getRangeDistance() == null ? 0 : effect.getRangeDistance();
        int distance = mapDistanceService.shortestDistance(
                gameSession.getMapConfigId(),
                command.getCurrentCellId(),
                effect.getTargetCellId(),
                range
        );
        return distance >= 0 && distance <= range;
    }

    private void insertCheckLog(GameCheckCommand command,
                                CheckLogVO checkLogView,
                                String resultType) {
        GameCheckLog checkLog = new GameCheckLog();
        checkLog.setGameId(command.getGameId());
        checkLog.setPlayerId(command.getPlayerId());
        checkLog.setStateVersion(command.getStateVersion());
        checkLog.setSourceType(command.getSourceType());
        checkLog.setDice(checkLogView.getDice());
        checkLog.setAttributeType(checkLogView.getAttributeType());
        checkLog.setAttributeValue(checkLogView.getAttributeValue());
        checkLog.setModifier(checkLogView.getModifier());
        checkLog.setFinalValue(checkLogView.getFinalValue());
        checkLog.setDifficulty(checkLogView.getDifficulty());
        checkLog.setResultType(resultType);
        gameCheckLogMapper.insert(checkLog);
    }
}
