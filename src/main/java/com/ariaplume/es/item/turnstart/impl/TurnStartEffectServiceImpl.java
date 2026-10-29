package com.ariaplume.es.item.turnstart.impl;

import com.ariaplume.es.boss.constant.DiscordChaosEffectIds;
import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.vo.ActionAnimationVO;
import com.ariaplume.es.game.vo.MovementResultVO;
import com.ariaplume.es.item.effect.check.ItemCheckModifierResult;
import com.ariaplume.es.item.effect.check.ItemCheckModifierService;
import com.ariaplume.es.item.turnstart.TurnStartEffectDecision;
import com.ariaplume.es.item.turnstart.TurnStartEffectResolveResult;
import com.ariaplume.es.item.turnstart.TurnStartEffectService;
import com.ariaplume.es.item.turnstart.entity.PendingTurnStartEffect;
import com.ariaplume.es.item.turnstart.mapper.PendingTurnStartEffectMapper;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.rule.check.constant.CheckConstants;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.shop.entity.PlayerItemDetail;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class TurnStartEffectServiceImpl implements TurnStartEffectService {

    private static final String EFFECT_STAFF = "STAFF_MAGIC_AS_ACTION_AND_GAP_TELEPORT";
    private static final String EFFECT_BADGE = "BADGE_TURN_START_SPEND_ALL_ACTION_MOVE_ANYWHERE";
    private static final String EFFECT_TRAILER = "TRAILER_LOAD_PLUS_1_NO_PARTNER_SWAP";
    private static final String EFFECT_TRAILER_LOAD_PLUS = "TRAILER_TEMP_LOAD_PLUS";
    private static final String EFFECT_TRAILER_LOAD_MINUS = "TRAILER_TEMP_LOAD_MINUS";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_EXECUTED = "EXECUTED";
    private static final String STATUS_SKIPPED = "SKIPPED";
    private static final String PAYLOAD_TARGET_CELL_ID = "targetCellId";
    private static final String PAYLOAD_MOVED_PLAYER_ID = "movedPlayerId";
    private static final String PAYLOAD_TARGET_PLAYER_ID = "targetPlayerId";
    private static final String PAYLOAD_DIRECTION = "direction";
    private static final String PAYLOAD_AMOUNT = "amount";
    private static final String DIRECTION_SPEED_TO_LOAD = "SPEED_TO_LOAD";
    private static final String DIRECTION_LOAD_TO_SPEED = "LOAD_TO_SPEED";
    private static final Set<String> OPTIONAL_EFFECT_IDS = Set.of(EFFECT_STAFF, EFFECT_BADGE, EFFECT_TRAILER);

    private final PendingTurnStartEffectMapper pendingTurnStartEffectMapper;
    private final PlayerItemMapper playerItemMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final CharacterConfigMapper characterConfigMapper;
    private final ItemCheckModifierService itemCheckModifierService;
    private final MapCellMapper mapCellMapper;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final PlayerEffectStateMapper playerEffectStateMapper;

    public TurnStartEffectServiceImpl(PendingTurnStartEffectMapper pendingTurnStartEffectMapper,
                                      PlayerItemMapper playerItemMapper,
                                      GamePlayerMapper gamePlayerMapper,
                                      CharacterConfigMapper characterConfigMapper,
                                      ItemCheckModifierService itemCheckModifierService,
                                      MapCellMapper mapCellMapper,
                                      PlayerPartnerMapper playerPartnerMapper,
                                      PlayerEffectStateMapper playerEffectStateMapper) {
        this.pendingTurnStartEffectMapper = pendingTurnStartEffectMapper;
        this.playerItemMapper = playerItemMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.characterConfigMapper = characterConfigMapper;
        this.itemCheckModifierService = itemCheckModifierService;
        this.mapCellMapper = mapCellMapper;
        this.playerPartnerMapper = playerPartnerMapper;
        this.playerEffectStateMapper = playerEffectStateMapper;
    }

    @Override
    public Set<String> implementedEffectIds() {
        return OPTIONAL_EFFECT_IDS;
    }

    @Override
    public void createPendingEffects(GameSession gameSession, GamePlayer gamePlayer, List<String> logs) {
        List<PlayerItemDetail> optionalItems = playerItemMapper.selectEquippedTurnStartOptionalItems(
                gameSession.getId(),
                gamePlayer.getId(),
                new ArrayList<>(OPTIONAL_EFFECT_IDS)
        );
        for (PlayerItemDetail item : optionalItems) {
            PendingTurnStartEffect pending = new PendingTurnStartEffect();
            pending.setGameId(gameSession.getId());
            pending.setPlayerId(gamePlayer.getId());
            pending.setTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
            pending.setSourcePlayerItemId(item.getPlayerItemId());
            pending.setItemId(item.getItemId());
            pending.setItemName(item.getItemName());
            pending.setEffectId(item.getSpecialEffectId());
            pending.setStatus(STATUS_ACTIVE);
            int inserted = pendingTurnStartEffectMapper.insertIgnore(pending);
            if (inserted > 0 && logs != null) {
                logs.add("Turn start option available: " + item.getItemName());
            }
        }
    }

    @Override
    public boolean hasPendingEffects(GameSession gameSession, GamePlayer gamePlayer) {
        if (gameSession == null || gamePlayer == null) {
            return false;
        }
        return pendingTurnStartEffectMapper.countActiveByGamePlayerTurn(
                gameSession.getId(),
                gamePlayer.getId(),
                safeTurnSeq(gameSession.getCurrentTurnSeq())
        ) > 0;
    }

    @Override
    public TurnStartEffectResolveResult resolveNextEffect(GameSession gameSession,
                                                          GamePlayer gamePlayer,
                                                          Long pendingEffectId,
                                                          TurnStartEffectDecision decision,
                                                          Map<String, Object> payload) {
        PendingTurnStartEffect pending = resolvePendingEffect(gameSession, gamePlayer, pendingEffectId);
        if (TurnStartEffectDecision.SKIP.equals(decision)) {
            if (!canSkip(pending)) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "this turn start effect cannot be skipped");
            }
            String message = "Skipped turn start effect: " + pending.getItemName();
            pendingTurnStartEffectMapper.updateStatus(pending.getId(), STATUS_SKIPPED, message);
            return new TurnStartEffectResolveResult(
                    pending.getId(),
                    GameConstants.RESULT_TYPE_TURN_START_EFFECT_SKIPPED,
                    null,
                    Collections.emptyList(),
                    Collections.singletonList(message)
            );
        }

        TurnStartEffectResolveResult result = executeEffect(gameSession, gamePlayer, pending, payload);
        String message = result.getLogs().isEmpty()
                ? "Executed turn start effect: " + pending.getItemName()
                : result.getLogs().get(result.getLogs().size() - 1);
        pendingTurnStartEffectMapper.updateStatus(pending.getId(), STATUS_EXECUTED, message);
        return result;
    }

    private PendingTurnStartEffect resolvePendingEffect(GameSession gameSession,
                                                        GamePlayer gamePlayer,
                                                        Long pendingEffectId) {
        Long turnSeq = safeTurnSeq(gameSession.getCurrentTurnSeq());
        PendingTurnStartEffect pending = pendingEffectId == null
                ? pendingTurnStartEffectMapper.selectFirstActiveByGamePlayerTurn(gameSession.getId(), gamePlayer.getId(), turnSeq)
                : pendingTurnStartEffectMapper.selectActiveById(pendingEffectId, gameSession.getId(), gamePlayer.getId(), turnSeq);
        if (pending == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no pending turn start effect");
        }
        return pending;
    }

    private TurnStartEffectResolveResult executeEffect(GameSession gameSession,
                                                       GamePlayer gamePlayer,
                                                       PendingTurnStartEffect pending,
                                                       Map<String, Object> payload) {
        if (EFFECT_STAFF.equals(pending.getEffectId())) {
            return executeStaff(gameSession, gamePlayer, pending);
        }
        if (EFFECT_BADGE.equals(pending.getEffectId())) {
            return executeBadge(gameSession, gamePlayer, pending, payload);
        }
        if (EFFECT_TRAILER.equals(pending.getEffectId())) {
            return executeTrailer(gameSession, gamePlayer, pending, payload);
        }
        if (DiscordChaosEffectIds.MOVE_PLAYER_TO_PLAYER.equals(pending.getEffectId())) {
            return executeDiscordMovePlayer(gameSession, pending, payload);
        }
        throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "unsupported turn start effect");
    }

    private boolean canSkip(PendingTurnStartEffect pending) {
        return OPTIONAL_EFFECT_IDS.contains(pending.getEffectId());
    }

    private TurnStartEffectResolveResult executeStaff(GameSession gameSession,
                                                      GamePlayer gamePlayer,
                                                      PendingTurnStartEffect pending) {
        CharacterConfig characterConfig = characterConfigMapper.selectById(gamePlayer.getInitialCharacterId());
        if (characterConfig == null) {
            throw new BusinessException(ErrorCode.CHARACTER_NOT_FOUND);
        }
        ItemCheckModifierResult modifiers = itemCheckModifierService.resolveModifiers(new GameCheckCommand(
                gameSession.getId(),
                gamePlayer.getId(),
                gamePlayer.getInitialCharacterId(),
                gamePlayer.getCurrentCellId(),
                gameSession.getStateVersion(),
                CheckConstants.CHECK_SOURCE_TURN_START_EFFECT,
                "MAGIC",
                0,
                0
        ), characterConfig);
        int magicAsAction = Math.max(0, safeInt(characterConfig.getAttrMagic()) + modifiers.getAttributeModifier());
        gamePlayerMapper.updateSpeedPoints(gamePlayer.getId(), magicAsAction);
        gamePlayer.setCurrentSpeedPoints(magicAsAction);
        String message = pending.getItemName() + ": magic becomes action points (" + magicAsAction + ")";
        return new TurnStartEffectResolveResult(
                pending.getId(),
                GameConstants.RESULT_TYPE_TURN_START_EFFECT_EXECUTED,
                null,
                Collections.emptyList(),
                Collections.singletonList(message)
        );
    }

    private TurnStartEffectResolveResult executeBadge(GameSession gameSession,
                                                      GamePlayer gamePlayer,
                                                      PendingTurnStartEffect pending,
                                                      Map<String, Object> payload) {
        if (gamePlayer.getCurrentSpeedPoints() == null || gamePlayer.getCurrentSpeedPoints() <= 0) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH);
        }
        Long targetCellId = resolveRequiredLong(payload, PAYLOAD_TARGET_CELL_ID);
        MapCell targetCell = mapCellMapper.selectById(targetCellId);
        if (targetCell == null || !gameSession.getMapConfigId().equals(targetCell.getMapId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "targetCellId is invalid");
        }

        Long fromCellId = gamePlayer.getCurrentCellId();
        MapCell fromCell = mapCellMapper.selectById(fromCellId);
        gamePlayerMapper.updateCurrentCellAndSpeedPoints(gamePlayer.getId(), targetCellId, 0);
        gamePlayer.setCurrentCellId(targetCellId);
        gamePlayer.setCurrentSpeedPoints(0);

        MovementResultVO movement = new MovementResultVO(
                fromCellId,
                fromCell == null ? null : fromCell.getCellCode(),
                fromCell == null ? null : fromCell.getCellName(),
                targetCellId,
                targetCell.getCellCode(),
                targetCell.getCellName(),
                targetCellId,
                targetCell.getCellCode(),
                targetCell.getCellName(),
                null,
                0
        );
        List<ActionAnimationVO> animations = Collections.singletonList(new ActionAnimationVO(
                GameConstants.ANIMATION_TYPE_PLAYER_MOVE,
                gamePlayer.getId(),
                fromCellId,
                targetCellId
        ));
        String message = pending.getItemName() + ": spent all action points and moved anywhere";
        return new TurnStartEffectResolveResult(
                pending.getId(),
                GameConstants.RESULT_TYPE_TURN_START_EFFECT_EXECUTED,
                movement,
                animations,
                Collections.singletonList(message)
        );
    }

    private TurnStartEffectResolveResult executeTrailer(GameSession gameSession,
                                                        GamePlayer gamePlayer,
                                                        PendingTurnStartEffect pending,
                                                        Map<String, Object> payload) {
        if (playerPartnerMapper.countActiveConsideredByGameAndPlayer(gameSession.getId(), gamePlayer.getId()) > 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "trailer swap requires no partner");
        }
        int amount = resolveOptionalPositiveInt(payload, PAYLOAD_AMOUNT, 1);
        String direction = resolveOptionalText(payload, PAYLOAD_DIRECTION, DIRECTION_SPEED_TO_LOAD)
                .toUpperCase(Locale.ROOT);
        if (DIRECTION_SPEED_TO_LOAD.equals(direction)) {
            return executeTrailerSpeedToLoad(gameSession, gamePlayer, pending, amount);
        }
        if (DIRECTION_LOAD_TO_SPEED.equals(direction)) {
            return executeTrailerLoadToSpeed(gameSession, gamePlayer, pending, amount);
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "direction must be SPEED_TO_LOAD or LOAD_TO_SPEED");
    }

    private TurnStartEffectResolveResult executeTrailerSpeedToLoad(GameSession gameSession,
                                                                   GamePlayer gamePlayer,
                                                                   PendingTurnStartEffect pending,
                                                                   int amount) {
        int currentSpeed = gamePlayer.getCurrentSpeedPoints() == null ? 0 : gamePlayer.getCurrentSpeedPoints();
        if (currentSpeed < amount) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "not enough action points");
        }
        int speedAfter = currentSpeed - amount;
        gamePlayerMapper.updateSpeedPoints(gamePlayer.getId(), speedAfter);
        gamePlayer.setCurrentSpeedPoints(speedAfter);
        insertTemporaryLoadEffect(gameSession, gamePlayer, pending, EFFECT_TRAILER_LOAD_PLUS, amount);
        String message = pending.getItemName() + ": converted " + amount + " action point(s) to load";
        return new TurnStartEffectResolveResult(
                pending.getId(),
                GameConstants.RESULT_TYPE_TURN_START_EFFECT_EXECUTED,
                null,
                Collections.emptyList(),
                Collections.singletonList(message)
        );
    }

    private TurnStartEffectResolveResult executeTrailerLoadToSpeed(GameSession gameSession,
                                                                   GamePlayer gamePlayer,
                                                                   PendingTurnStartEffect pending,
                                                                   int amount) {
        int freeLoad = resolveLoadCapacity(gamePlayer) - playerItemMapper.countLoadItems(
                gamePlayer.getGameId(),
                gamePlayer.getId()
        );
        if (freeLoad < amount) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "not enough free load");
        }
        int currentSpeed = gamePlayer.getCurrentSpeedPoints() == null ? 0 : gamePlayer.getCurrentSpeedPoints();
        int speedAfter = currentSpeed + amount;
        gamePlayerMapper.updateSpeedPoints(gamePlayer.getId(), speedAfter);
        gamePlayer.setCurrentSpeedPoints(speedAfter);
        insertTemporaryLoadEffect(gameSession, gamePlayer, pending, EFFECT_TRAILER_LOAD_MINUS, amount);
        String message = pending.getItemName() + ": converted " + amount + " free load to action point(s)";
        return new TurnStartEffectResolveResult(
                pending.getId(),
                GameConstants.RESULT_TYPE_TURN_START_EFFECT_EXECUTED,
                null,
                Collections.emptyList(),
                Collections.singletonList(message)
        );
    }

    private void insertTemporaryLoadEffect(GameSession gameSession,
                                           GamePlayer gamePlayer,
                                           PendingTurnStartEffect pending,
                                           String effectId,
                                           int amount) {
        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(gameSession.getId());
        effectState.setSourcePlayerId(gamePlayer.getId());
        effectState.setTargetPlayerId(gamePlayer.getId());
        effectState.setSourceItemId(pending.getSourcePlayerItemId());
        effectState.setSpecialEffectId(effectId);
        effectState.setStatus(STATUS_ACTIVE);
        effectState.setStartRound(gameSession.getCurrentRound());
        effectState.setStartTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setExpireTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setRemainingTriggerCount(amount);
        playerEffectStateMapper.insert(effectState);
    }

    private int resolveLoadCapacity(GamePlayer gamePlayer) {
        CharacterConfig characterConfig = characterConfigMapper.selectById(gamePlayer.getInitialCharacterId());
        int baseCapacity = characterConfig == null || characterConfig.getAttrStrength() == null
                ? 0
                : characterConfig.getAttrStrength();
        Integer loadBonus = playerItemMapper.sumEquippedLoadBonus(gamePlayer.getGameId(), gamePlayer.getId());
        Integer activeLoadDelta = playerItemMapper.sumActiveLoadDelta(gamePlayer.getGameId(), gamePlayer.getId());
        return baseCapacity + safeInt(loadBonus) + safeInt(activeLoadDelta);
    }

    private TurnStartEffectResolveResult executeDiscordMovePlayer(GameSession gameSession,
                                                                  PendingTurnStartEffect pending,
                                                                  Map<String, Object> payload) {
        Long movedPlayerId = resolveRequiredLong(payload, PAYLOAD_MOVED_PLAYER_ID);
        Long targetPlayerId = resolveRequiredLong(payload, PAYLOAD_TARGET_PLAYER_ID);
        if (movedPlayerId.equals(targetPlayerId)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "movedPlayerId and targetPlayerId must be different");
        }

        GamePlayer movedPlayer = gamePlayerMapper.selectById(movedPlayerId);
        GamePlayer targetPlayer = gamePlayerMapper.selectById(targetPlayerId);
        if (!isPlayerInGame(gameSession, movedPlayer) || !isPlayerInGame(gameSession, targetPlayer)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "target player is invalid");
        }

        Long fromCellId = movedPlayer.getCurrentCellId();
        Long toCellId = targetPlayer.getCurrentCellId();
        MapCell fromCell = mapCellMapper.selectById(fromCellId);
        MapCell toCell = mapCellMapper.selectById(toCellId);
        gamePlayerMapper.updateCurrentCellAndSpeedPoints(
                movedPlayer.getId(),
                toCellId,
                movedPlayer.getCurrentSpeedPoints()
        );
        movedPlayer.setCurrentCellId(toCellId);

        MovementResultVO movement = new MovementResultVO(
                fromCellId,
                fromCell == null ? null : fromCell.getCellCode(),
                fromCell == null ? null : fromCell.getCellName(),
                toCellId,
                toCell == null ? null : toCell.getCellCode(),
                toCell == null ? null : toCell.getCellName(),
                toCellId,
                toCell == null ? null : toCell.getCellCode(),
                toCell == null ? null : toCell.getCellName(),
                null,
                movedPlayer.getCurrentSpeedPoints()
        );
        List<ActionAnimationVO> animations = Collections.singletonList(new ActionAnimationVO(
                GameConstants.ANIMATION_TYPE_PLAYER_MOVE,
                movedPlayer.getId(),
                fromCellId,
                toCellId
        ));
        String message = "Discord chaos: player " + movedPlayer.getId()
                + " moved to player " + targetPlayer.getId();
        return new TurnStartEffectResolveResult(
                pending.getId(),
                GameConstants.RESULT_TYPE_TURN_START_EFFECT_EXECUTED,
                movement,
                animations,
                Collections.singletonList(message)
        );
    }

    private Long resolveRequiredLong(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, key + " is required");
        }
        Object rawValue = payload.get(key);
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException exception) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be a number");
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be a number");
    }

    private int resolveOptionalPositiveInt(Map<String, Object> payload, String key, int defaultValue) {
        if (payload == null || !payload.containsKey(key)) {
            return defaultValue;
        }
        Object rawValue = payload.get(key);
        int value;
        if (rawValue instanceof Number number) {
            value = number.intValue();
        } else if (rawValue instanceof String text && !text.isBlank()) {
            try {
                value = Integer.parseInt(text.trim());
            } catch (NumberFormatException exception) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be a positive number");
            }
        } else {
            throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be a positive number");
        }
        if (value < 1) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be positive");
        }
        return value;
    }

    private String resolveOptionalText(Map<String, Object> payload, String key, String defaultValue) {
        if (payload == null || !payload.containsKey(key)) {
            return defaultValue;
        }
        Object rawValue = payload.get(key);
        if (rawValue instanceof String text && !text.isBlank()) {
            return text.trim();
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be text");
    }

    private Long safeTurnSeq(Long turnSeq) {
        return turnSeq == null || turnSeq < 1 ? 1L : turnSeq;
    }

    private boolean isPlayerInGame(GameSession gameSession, GamePlayer gamePlayer) {
        return gamePlayer != null && gameSession.getId().equals(gamePlayer.getGameId());
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
