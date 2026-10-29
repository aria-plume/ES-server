package com.ariaplume.es.character.service.impl;

import com.ariaplume.es.character.constant.CharacterSkillEffectIds;
import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.character.service.result.CharacterCheckModifierResult;
import com.ariaplume.es.character.service.result.CharacterSkillUseResult;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.shop.entity.GameItemCard;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import com.ariaplume.es.shop.service.ItemDeckService;
import com.ariaplume.es.shop.service.PlayerInventoryService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class CharacterSkillServiceImpl implements CharacterSkillService {

    private static final int CHANCE_DICE_LIMIT = 2;
    private static final int HONG_FANG_LIMIT = 1;
    private static final int ORANGE_FEATHER_LIMIT = 1;
    private static final int YE_LING_LIMIT = 1;
    private static final int XUN_YU_LIMIT = 1;
    private static final int EGG_WHITE_FREE_RAILWAY_LIMIT = 2;
    private static final int BIG_BRIAN_ATTRIBUTE_MODIFIER = 1;
    private static final int EQUATIONS_START_DRAW_COUNT = 3;
    private static final int CHANCE_DICE_VALUE_MODIFIER = 3;
    private static final int HONG_FANG_DICE_OVERRIDE = 6;
    private static final int DAN_QING_WIN_TARGET_PRESTIGE_BONUS = 2;
    private static final int XUN_YU_REWARD_COINS = 4;
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_CONSUMED = "CONSUMED";
    private static final String WEATHER_FACTORY_TAG = "WEATHER_FACTORY";
    private static final String CARD_STATUS_CHARACTER_CHOICE = "CHARACTER_CHOICE";
    private static final String SOURCE_TAG_CHARACTER_EQUATIONS = "CHARACTER_EQUATIONS";
    private static final String PAYLOAD_ATTRIBUTE_TYPE = "attributeType";
    private static final String PAYLOAD_ITEM_CARD_ID = "itemCardId";
    private static final String PAYLOAD_PLAYER_ITEM_ID = "playerItemId";
    private static final String PAYLOAD_ITEM_CATEGORY = "itemCategory";
    private static final Set<String> ATTRIBUTE_TYPES = Set.of(
            "STRENGTH",
            "SPEED",
            "SOCIAL",
            "CHARM",
            "MAGIC",
            "MIND"
    );

    private static final Set<String> ACTIVE_EFFECT_IDS = Set.of(
            CharacterSkillEffectIds.CHANCE_DICE_CHECK_RESULT_PLUS_3,
            CharacterSkillEffectIds.HONG_FANG_SET_DICE_6,
            CharacterSkillEffectIds.YE_LING_EXTRA_TURN_PENDING,
            CharacterSkillEffectIds.BIG_BRIAN_SHAPESHIFT_ATTR_PLUS_1,
            CharacterSkillEffectIds.EQUATIONS_START_DRAW_ITEM_3_CHOOSE_1,
            CharacterSkillEffectIds.TURBID_STAR_CHANGE_ITEM_CATEGORY
    );

    private static final Set<String> IMPLEMENTED_EFFECT_IDS = Set.of(
            CharacterSkillEffectIds.CHANCE_DICE_CHECK_RESULT_PLUS_3,
            CharacterSkillEffectIds.HONG_FANG_SET_DICE_6,
            CharacterSkillEffectIds.ORANGE_FEATHER_ACCEPT_QUEST_ANYWHERE,
            CharacterSkillEffectIds.YE_LING_EXTRA_TURN_PENDING,
            CharacterSkillEffectIds.DAN_QING_WIN_TARGET_22_PRESTIGE,
            CharacterSkillEffectIds.XUN_YU_WEATHER_FACTORY_COINS,
            CharacterSkillEffectIds.EGG_WHITE_FREE_RAILWAY_2,
            CharacterSkillEffectIds.BIG_BRIAN_SHAPESHIFT_ATTR_PLUS_1,
            CharacterSkillEffectIds.EQUATIONS_START_DRAW_ITEM_3_CHOOSE_1,
            CharacterSkillEffectIds.TURBID_STAR_CHANGE_ITEM_CATEGORY
    );

    private final CharacterConfigMapper characterConfigMapper;
    private final PlayerEffectStateMapper playerEffectStateMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final GameItemCardMapper gameItemCardMapper;
    private final PlayerItemMapper playerItemMapper;
    private final ItemConfigMapper itemConfigMapper;
    private final ItemDeckService itemDeckService;
    private final PlayerInventoryService playerInventoryService;

    public CharacterSkillServiceImpl(CharacterConfigMapper characterConfigMapper,
                                     PlayerEffectStateMapper playerEffectStateMapper,
                                     GamePlayerMapper gamePlayerMapper,
                                     GameItemCardMapper gameItemCardMapper,
                                     PlayerItemMapper playerItemMapper,
                                     ItemConfigMapper itemConfigMapper,
                                     ItemDeckService itemDeckService,
                                     PlayerInventoryService playerInventoryService) {
        this.characterConfigMapper = characterConfigMapper;
        this.playerEffectStateMapper = playerEffectStateMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.gameItemCardMapper = gameItemCardMapper;
        this.playerItemMapper = playerItemMapper;
        this.itemConfigMapper = itemConfigMapper;
        this.itemDeckService = itemDeckService;
        this.playerInventoryService = playerInventoryService;
    }

    @Override
    public boolean hasAvailableSkill(GameSession gameSession, GamePlayer gamePlayer) {
        CharacterConfig characterConfig = resolveCharacter(gamePlayer);
        String effectId = normalize(characterConfig.getSkillEffectId());
        if (CharacterSkillEffectIds.BIG_BRIAN_SHAPESHIFT_ATTR_PLUS_1.equals(effectId)) {
            return playerEffectStateMapper.countActiveByTargetAndEffectPrefix(
                    gameSession.getId(),
                    gamePlayer.getId(),
                    bigBrianEffectPrefix()
            ) <= 0;
        }
        if (CharacterSkillEffectIds.EQUATIONS_START_DRAW_ITEM_3_CHOOSE_1.equals(effectId)) {
            return !selectEquationChoiceCards(gameSession.getId(), gamePlayer.getId()).isEmpty();
        }
        if (CharacterSkillEffectIds.TURBID_STAR_CHANGE_ITEM_CATEGORY.equals(effectId)) {
            return playerEffectStateMapper.countActiveByTargetAndEffectPrefix(
                    gameSession.getId(),
                    gamePlayer.getId(),
                    turbidStarEffectPrefix()
            ) <= 0;
        }
        return ACTIVE_EFFECT_IDS.contains(effectId)
                && !hasPendingEffect(gameSession.getId(), gamePlayer.getId(), effectId)
                && countUsed(gameSession.getId(), gamePlayer.getId(), effectId) < resolveLimit(effectId);
    }

    @Override
    public CharacterSkillUseResult prepareSkill(GameSession gameSession,
                                                GamePlayer gamePlayer,
                                                Map<String, Object> payload) {
        CharacterConfig characterConfig = resolveCharacter(gamePlayer);
        String effectId = normalize(characterConfig.getSkillEffectId());
        String requestedEffectId = resolveOptionalText(payload, "skillEffectId");
        if (requestedEffectId != null && !effectId.equals(requestedEffectId)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "skillEffectId does not match current character");
        }
        if (!ACTIVE_EFFECT_IDS.contains(effectId)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "character skill is not implemented");
        }
        if (CharacterSkillEffectIds.BIG_BRIAN_SHAPESHIFT_ATTR_PLUS_1.equals(effectId)) {
            return prepareBigBrianShapeshift(gameSession, gamePlayer, characterConfig, payload);
        }
        if (CharacterSkillEffectIds.EQUATIONS_START_DRAW_ITEM_3_CHOOSE_1.equals(effectId)) {
            return chooseEquationsStartItem(gameSession, gamePlayer, characterConfig, payload);
        }
        if (CharacterSkillEffectIds.TURBID_STAR_CHANGE_ITEM_CATEGORY.equals(effectId)) {
            return prepareTurbidStarCategoryChange(gameSession, gamePlayer, characterConfig, payload);
        }
        if (hasPendingEffect(gameSession.getId(), gamePlayer.getId(), effectId)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "character skill is already prepared");
        }
        int limit = resolveLimit(effectId);
        if (countUsed(gameSession.getId(), gamePlayer.getId(), effectId) >= limit) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "character skill usage limit reached");
        }

        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(gameSession.getId());
        effectState.setSourcePlayerId(gamePlayer.getId());
        effectState.setTargetPlayerId(gamePlayer.getId());
        effectState.setSpecialEffectId(effectId);
        effectState.setStatus(STATUS_ACTIVE);
        effectState.setStartRound(gameSession.getCurrentRound());
        effectState.setStartTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setRemainingTriggerCount(1);
        playerEffectStateMapper.insert(effectState);

        return new CharacterSkillUseResult(
                effectId,
                List.of(characterConfig.getName() + " prepared skill: " + characterConfig.getSkillName())
        );
    }

    @Override
    public void initializeStartGameSkill(GameSession gameSession, GamePlayer gamePlayer) {
        if (gameSession == null || gamePlayer == null) {
            return;
        }
        CharacterConfig characterConfig = resolveCharacter(gamePlayer);
        String effectId = normalize(characterConfig.getSkillEffectId());
        if (!CharacterSkillEffectIds.EQUATIONS_START_DRAW_ITEM_3_CHOOSE_1.equals(effectId)) {
            return;
        }
        if (!selectEquationChoiceCards(gameSession.getId(), gamePlayer.getId()).isEmpty()) {
            return;
        }
        for (int i = 0; i < EQUATIONS_START_DRAW_COUNT; i++) {
            GameItemCard card = itemDeckService.drawItemCard(gameSession.getId());
            if (card == null) {
                return;
            }
            gameItemCardMapper.moveToPlayer(
                    card.getId(),
                    gamePlayer.getId(),
                    null,
                    CARD_STATUS_CHARACTER_CHOICE
            );
        }
    }

    @Override
    public CharacterCheckModifierResult resolveAndConsumeCheckModifier(GameCheckCommand command) {
        PlayerEffectState chanceDice = firstActiveEffect(
                command.getGameId(),
                command.getPlayerId(),
                CharacterSkillEffectIds.CHANCE_DICE_CHECK_RESULT_PLUS_3
        );
        PlayerEffectState hongFang = firstActiveEffect(
                command.getGameId(),
                command.getPlayerId(),
                CharacterSkillEffectIds.HONG_FANG_SET_DICE_6
        );
        int valueModifier = 0;
        Integer diceOverride = null;
        if (chanceDice != null) {
            playerEffectStateMapper.consumeOneTrigger(chanceDice.getId());
            valueModifier += CHANCE_DICE_VALUE_MODIFIER;
        }
        if (hongFang != null) {
            playerEffectStateMapper.consumeOneTrigger(hongFang.getId());
            diceOverride = HONG_FANG_DICE_OVERRIDE;
        }
        return new CharacterCheckModifierResult(valueModifier, diceOverride);
    }

    @Override
    public boolean hasPendingExtraTurn(GameSession gameSession, GamePlayer currentPlayer) {
        return hasPendingEffect(
                gameSession.getId(),
                currentPlayer.getId(),
                CharacterSkillEffectIds.YE_LING_EXTRA_TURN_PENDING
        );
    }

    @Override
    public void consumePendingExtraTurn(GameSession gameSession, GamePlayer currentPlayer, List<String> logs) {
        PlayerEffectState pendingEffect = firstActiveEffect(
                gameSession.getId(),
                currentPlayer.getId(),
                CharacterSkillEffectIds.YE_LING_EXTRA_TURN_PENDING
        );
        if (pendingEffect == null) {
            return;
        }
        playerEffectStateMapper.consumeOneTrigger(pendingEffect.getId());
        addLog(logs, "Ye Ling skill resolved: gained one extra turn.");
    }

    @Override
    public void applyAfterMoveArrival(GameSession gameSession,
                                      GamePlayer gamePlayer,
                                      MapCell targetCell,
                                      List<String> logs) {
        if (gameSession == null || gamePlayer == null || targetCell == null) {
            return;
        }
        CharacterConfig characterConfig = resolveCharacter(gamePlayer);
        String effectId = normalize(characterConfig.getSkillEffectId());
        if (!CharacterSkillEffectIds.XUN_YU_WEATHER_FACTORY_COINS.equals(effectId)) {
            return;
        }
        if (!hasInteractionTag(targetCell, WEATHER_FACTORY_TAG)) {
            return;
        }
        if (countUsed(gameSession.getId(), gamePlayer.getId(), effectId) >= XUN_YU_LIMIT) {
            return;
        }

        GamePlayer latestPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        int coinsBefore = latestPlayer == null ? safeInt(gamePlayer.getCoins()) : safeInt(latestPlayer.getCoins());
        int coinsAfter = coinsBefore + XUN_YU_REWARD_COINS;
        gamePlayerMapper.updateCoins(gamePlayer.getId(), coinsAfter);
        gamePlayer.setCoins(coinsAfter);
        insertConsumedEffectState(gameSession, gamePlayer, effectId);
        addLog(logs, characterConfig.getName() + " arrived at Weather Factory and gained 4 coins.");
    }

    @Override
    public int resolveWinTargetPrestige(GamePlayer gamePlayer, int defaultTargetPrestige) {
        CharacterConfig characterConfig = resolveCharacter(gamePlayer);
        String effectId = normalize(characterConfig.getSkillEffectId());
        if (CharacterSkillEffectIds.DAN_QING_WIN_TARGET_22_PRESTIGE.equals(effectId)) {
            return defaultTargetPrestige + DAN_QING_WIN_TARGET_PRESTIGE_BONUS;
        }
        return defaultTargetPrestige;
    }

    @Override
    public boolean canAcceptQuestAnywhere(GameSession gameSession, GamePlayer gamePlayer) {
        CharacterConfig characterConfig = resolveCharacter(gamePlayer);
        String effectId = normalize(characterConfig.getSkillEffectId());
        return CharacterSkillEffectIds.ORANGE_FEATHER_ACCEPT_QUEST_ANYWHERE.equals(effectId)
                && countUsed(gameSession.getId(), gamePlayer.getId(), effectId) < ORANGE_FEATHER_LIMIT;
    }

    @Override
    public void markAcceptQuestAnywhereUsed(GameSession gameSession, GamePlayer gamePlayer) {
        if (!canAcceptQuestAnywhere(gameSession, gamePlayer)) {
            return;
        }
        insertConsumedEffectState(
                gameSession,
                gamePlayer,
                CharacterSkillEffectIds.ORANGE_FEATHER_ACCEPT_QUEST_ANYWHERE
        );
    }

    @Override
    public boolean canUseFreeRailway(GameSession gameSession, GamePlayer gamePlayer) {
        CharacterConfig characterConfig = resolveCharacter(gamePlayer);
        String effectId = normalize(characterConfig.getSkillEffectId());
        return CharacterSkillEffectIds.EGG_WHITE_FREE_RAILWAY_2.equals(effectId)
                && countUsed(gameSession.getId(), gamePlayer.getId(), effectId) < EGG_WHITE_FREE_RAILWAY_LIMIT;
    }

    @Override
    public void markFreeRailwayUsed(GameSession gameSession, GamePlayer gamePlayer) {
        if (!canUseFreeRailway(gameSession, gamePlayer)) {
            return;
        }
        insertConsumedEffectState(
                gameSession,
                gamePlayer,
                CharacterSkillEffectIds.EGG_WHITE_FREE_RAILWAY_2
        );
    }

    @Override
    public Set<String> implementedEffectIds() {
        return IMPLEMENTED_EFFECT_IDS;
    }

    private CharacterConfig resolveCharacter(GamePlayer gamePlayer) {
        CharacterConfig characterConfig = characterConfigMapper.selectById(gamePlayer.getInitialCharacterId());
        if (characterConfig == null) {
            throw new BusinessException(ErrorCode.CHARACTER_NOT_FOUND);
        }
        return characterConfig;
    }

    private int resolveLimit(String effectId) {
        if (CharacterSkillEffectIds.CHANCE_DICE_CHECK_RESULT_PLUS_3.equals(effectId)) {
            return CHANCE_DICE_LIMIT;
        }
        if (CharacterSkillEffectIds.HONG_FANG_SET_DICE_6.equals(effectId)) {
            return HONG_FANG_LIMIT;
        }
        if (CharacterSkillEffectIds.YE_LING_EXTRA_TURN_PENDING.equals(effectId)) {
            return YE_LING_LIMIT;
        }
        if (CharacterSkillEffectIds.ORANGE_FEATHER_ACCEPT_QUEST_ANYWHERE.equals(effectId)) {
            return ORANGE_FEATHER_LIMIT;
        }
        if (CharacterSkillEffectIds.XUN_YU_WEATHER_FACTORY_COINS.equals(effectId)) {
            return XUN_YU_LIMIT;
        }
        if (CharacterSkillEffectIds.EGG_WHITE_FREE_RAILWAY_2.equals(effectId)) {
            return EGG_WHITE_FREE_RAILWAY_LIMIT;
        }
        if (CharacterSkillEffectIds.BIG_BRIAN_SHAPESHIFT_ATTR_PLUS_1.equals(effectId)) {
            return 1;
        }
        if (CharacterSkillEffectIds.EQUATIONS_START_DRAW_ITEM_3_CHOOSE_1.equals(effectId)) {
            return 1;
        }
        if (CharacterSkillEffectIds.TURBID_STAR_CHANGE_ITEM_CATEGORY.equals(effectId)) {
            return 1;
        }
        return 0;
    }

    private CharacterSkillUseResult chooseEquationsStartItem(GameSession gameSession,
                                                             GamePlayer gamePlayer,
                                                             CharacterConfig characterConfig,
                                                             Map<String, Object> payload) {
        Long itemCardId = resolveRequiredLong(payload, PAYLOAD_ITEM_CARD_ID);
        List<GameItemCard> choiceCards = selectEquationChoiceCards(gameSession.getId(), gamePlayer.getId());
        GameItemCard selectedCard = null;
        for (GameItemCard choiceCard : choiceCards) {
            if (itemCardId.equals(choiceCard.getId())) {
                selectedCard = choiceCard;
                break;
            }
        }
        if (selectedCard == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "itemCardId is not a pending character choice");
        }

        ItemConfig itemConfig = itemConfigMapper.selectById(selectedCard.getItemId());
        if (itemConfig == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "drawn item config is not available");
        }
        playerInventoryService.validateCanGainItem(gamePlayer, 1);

        PlayerItem playerItem = new PlayerItem();
        playerItem.setGameId(gameSession.getId());
        playerItem.setPlayerId(gamePlayer.getId());
        playerItem.setItemId(selectedCard.getItemId());
        playerItem.setItemCardId(selectedCard.getId());
        playerItem.setLocation(ItemConstants.ITEM_LOCATION_HAND);
        playerItem.setSourceTag(SOURCE_TAG_CHARACTER_EQUATIONS);
        playerItemMapper.insert(playerItem);

        gameItemCardMapper.moveToPlayer(
                selectedCard.getId(),
                gamePlayer.getId(),
                playerItem.getId(),
                ItemConstants.ITEM_LOCATION_HAND
        );
        gameItemCardMapper.movePlayerCardsToDeckExcept(
                gameSession.getId(),
                gamePlayer.getId(),
                CARD_STATUS_CHARACTER_CHOICE,
                selectedCard.getId()
        );

        return new CharacterSkillUseResult(
                CharacterSkillEffectIds.EQUATIONS_START_DRAW_ITEM_3_CHOOSE_1,
                List.of(characterConfig.getName() + " chose start item: " + itemConfig.getItemName())
        );
    }

    private CharacterSkillUseResult prepareTurbidStarCategoryChange(GameSession gameSession,
                                                                    GamePlayer gamePlayer,
                                                                    CharacterConfig characterConfig,
                                                                    Map<String, Object> payload) {
        if (playerEffectStateMapper.countActiveByTargetAndEffectPrefix(
                gameSession.getId(),
                gamePlayer.getId(),
                turbidStarEffectPrefix()
        ) > 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "character skill usage limit reached");
        }

        Long playerItemId = resolveRequiredLong(payload, PAYLOAD_PLAYER_ITEM_ID);
        String itemCategory = resolveRequiredText(payload, PAYLOAD_ITEM_CATEGORY);
        PlayerItem playerItem = playerItemMapper.selectById(playerItemId);
        if (playerItem == null
                || !gameSession.getId().equals(playerItem.getGameId())
                || !gamePlayer.getId().equals(playerItem.getPlayerId())
                || !isOwnedItemLocation(playerItem.getLocation())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "player item is not available");
        }
        ItemConfig itemConfig = itemConfigMapper.selectById(playerItem.getItemId());
        if (itemConfig == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "item config is not available");
        }

        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(gameSession.getId());
        effectState.setSourcePlayerId(gamePlayer.getId());
        effectState.setTargetPlayerId(gamePlayer.getId());
        effectState.setSourceItemId(playerItem.getId());
        effectState.setSpecialEffectId(turbidStarEffectId(itemCategory));
        effectState.setStatus(STATUS_ACTIVE);
        effectState.setStartRound(gameSession.getCurrentRound());
        effectState.setStartTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setRemainingTriggerCount(null);
        playerEffectStateMapper.insert(effectState);

        return new CharacterSkillUseResult(
                CharacterSkillEffectIds.TURBID_STAR_CHANGE_ITEM_CATEGORY,
                List.of(characterConfig.getName() + " changed " + itemConfig.getItemName()
                        + " category to " + itemCategory + ".")
        );
    }

    private CharacterSkillUseResult prepareBigBrianShapeshift(GameSession gameSession,
                                                              GamePlayer gamePlayer,
                                                              CharacterConfig characterConfig,
                                                              Map<String, Object> payload) {
        if (playerEffectStateMapper.countActiveByTargetAndEffectPrefix(
                gameSession.getId(),
                gamePlayer.getId(),
                bigBrianEffectPrefix()
        ) > 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "character skill usage limit reached");
        }
        String attributeType = resolveRequiredAttributeType(payload);
        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(gameSession.getId());
        effectState.setSourcePlayerId(gamePlayer.getId());
        effectState.setTargetPlayerId(gamePlayer.getId());
        effectState.setSpecialEffectId(bigBrianEffectId(attributeType));
        effectState.setStatus(STATUS_ACTIVE);
        effectState.setStartRound(gameSession.getCurrentRound());
        effectState.setStartTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setExpireTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setRemainingTriggerCount(null);
        playerEffectStateMapper.insert(effectState);

        return new CharacterSkillUseResult(
                CharacterSkillEffectIds.BIG_BRIAN_SHAPESHIFT_ATTR_PLUS_1,
                List.of(characterConfig.getName() + " chose " + attributeType + " +"
                        + BIG_BRIAN_ATTRIBUTE_MODIFIER + " until this turn ends.")
        );
    }

    private boolean hasPendingEffect(Long gameId, Long playerId, String effectId) {
        return playerEffectStateMapper.countActiveByTargetAndEffect(gameId, playerId, effectId) > 0;
    }

    private int countUsed(Long gameId, Long playerId, String effectId) {
        return playerEffectStateMapper.countByTargetAndEffect(gameId, playerId, effectId);
    }

    private PlayerEffectState firstActiveEffect(Long gameId, Long playerId, String effectId) {
        List<PlayerEffectState> effects = playerEffectStateMapper.selectActiveByTargetAndEffect(
                gameId,
                playerId,
                effectId
        );
        return effects.isEmpty() ? null : effects.get(0);
    }

    private List<GameItemCard> selectEquationChoiceCards(Long gameId, Long playerId) {
        return gameItemCardMapper.selectPlayerCardsByStatus(
                gameId,
                playerId,
                CARD_STATUS_CHARACTER_CHOICE
        );
    }

    private String resolveOptionalText(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            return null;
        }
        Object rawValue = payload.get(key);
        return rawValue == null ? null : normalize(String.valueOf(rawValue));
    }

    private String resolveRequiredText(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, key + " is required");
        }
        Object rawValue = payload.get(key);
        String text = rawValue == null ? "" : String.valueOf(rawValue).trim();
        if (text.isBlank()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, key + " is invalid");
        }
        return text;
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
                return Long.valueOf(text);
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, key + " is invalid");
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, key + " is invalid");
    }

    private String resolveRequiredAttributeType(Map<String, Object> payload) {
        String attributeType = resolveOptionalText(payload, PAYLOAD_ATTRIBUTE_TYPE);
        if (attributeType == null || !ATTRIBUTE_TYPES.contains(attributeType)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "attributeType is invalid");
        }
        return attributeType;
    }

    private String normalize(String text) {
        return text == null ? "" : text.trim().toUpperCase();
    }

    private String bigBrianEffectPrefix() {
        return CharacterSkillEffectIds.BIG_BRIAN_SHAPESHIFT_ATTR_PLUS_1 + "_";
    }

    private String bigBrianEffectId(String attributeType) {
        return bigBrianEffectPrefix() + attributeType;
    }

    private String turbidStarEffectPrefix() {
        return CharacterSkillEffectIds.TURBID_STAR_CHANGE_ITEM_CATEGORY + "_";
    }

    private String turbidStarEffectId(String itemCategory) {
        return turbidStarEffectPrefix() + itemCategory.trim();
    }

    private long safeTurnSeq(Long turnSeq) {
        return turnSeq == null || turnSeq < 1 ? 1L : turnSeq;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private boolean isOwnedItemLocation(String location) {
        return ItemConstants.ITEM_LOCATION_HAND.equals(location)
                || ItemConstants.ITEM_LOCATION_EQUIPPED.equals(location);
    }

    private void insertConsumedEffectState(GameSession gameSession, GamePlayer gamePlayer, String effectId) {
        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(gameSession.getId());
        effectState.setSourcePlayerId(gamePlayer.getId());
        effectState.setTargetPlayerId(gamePlayer.getId());
        effectState.setSpecialEffectId(effectId);
        effectState.setStatus(STATUS_CONSUMED);
        effectState.setStartRound(gameSession.getCurrentRound());
        effectState.setStartTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setRemainingTriggerCount(0);
        playerEffectStateMapper.insert(effectState);
    }

    private boolean hasInteractionTag(MapCell cell, String expectedTag) {
        if (cell == null || cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }
        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if (expectedTag.equalsIgnoreCase(tag.trim())) {
                return true;
            }
        }
        return false;
    }

    private void addLog(List<String> logs, String message) {
        if (logs != null && message != null && !message.isBlank()) {
            logs.add(message);
        }
    }
}
