package com.ariaplume.es.steal.service.impl;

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
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.item.effect.check.ItemCheckModifierResult;
import com.ariaplume.es.item.effect.check.ItemCheckModifierService;
import com.ariaplume.es.partner.entity.PlayerPartner;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.partner.service.PartnerCheckModifierService;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import com.ariaplume.es.rule.check.GameCheckService;
import com.ariaplume.es.rule.check.constant.CheckConstants;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.rule.check.vo.GameCheckResult;
import com.ariaplume.es.shop.entity.GameItemCard;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.entity.ShopShelfItem;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import com.ariaplume.es.shop.mapper.ShopShelfMapper;
import com.ariaplume.es.shop.service.ItemDeckService;
import com.ariaplume.es.shop.service.PlayerInventoryService;
import com.ariaplume.es.steal.entity.StealAttemptRecord;
import com.ariaplume.es.steal.effect.StealEffectService;
import com.ariaplume.es.steal.mapper.StealAttemptRecordMapper;
import com.ariaplume.es.steal.service.StealActionService;
import com.ariaplume.es.steal.service.result.StealActionResult;
import com.ariaplume.es.work.mapper.WorkConfigMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class StealActionServiceImpl implements StealActionService {

    private static final String TARGET_TYPE_WORK = "WORK";
    private static final String TARGET_TYPE_MARKET = "MARKET";
    private static final String TARGET_TYPE_PLAYER = "PLAYER";
    private static final String REWARD_TYPE_COINS = "COINS";
    private static final String REWARD_TYPE_ITEM = "ITEM";
    private static final String REWARD_TYPE_PARTNER = "PARTNER";
    private static final String REWARD_TYPE_QUEST = "QUEST";
    private static final String RECORD_RESULT_SUCCESS = "SUCCESS";
    private static final String RECORD_RESULT_FAIL = "FAIL";
    private static final String EFFECT_STEAL_JAIL_SKIP_TURN = "STEAL_JAIL_SKIP_TURN";
    private static final String EFFECT_WISH_BOOK = "WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE";
    private static final int WORK_STEAL_DIFFICULTY = 7;
    private static final int MARKET_STEAL_DIFFICULTY = 8;
    private static final int TRIXIE_ESCAPE_DIFFICULTY = 6;
    private static final int WORK_STEAL_REWARD_COINS = 2;
    private static final int PLAYER_STEAL_COINS = 3;

    private final CharacterConfigMapper characterConfigMapper;
    private final GameCheckService gameCheckService;
    private final ItemCheckModifierService itemCheckModifierService;
    private final GamePlayerMapper gamePlayerMapper;
    private final WorkConfigMapper workConfigMapper;
    private final ShopShelfMapper shopShelfMapper;
    private final ItemConfigMapper itemConfigMapper;
    private final PlayerItemMapper playerItemMapper;
    private final GameItemCardMapper gameItemCardMapper;
    private final ItemDeckService itemDeckService;
    private final PlayerInventoryService playerInventoryService;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final PlayerQuestMapper playerQuestMapper;
    private final PlayerEffectStateMapper playerEffectStateMapper;
    private final StealAttemptRecordMapper stealAttemptRecordMapper;
    private final StealEffectService stealEffectService;
    private final TeamAttributeService teamAttributeService;
    private final PartnerCheckModifierService partnerCheckModifierService;
    private final PartnerSkillRuleService partnerSkillRuleService;

    public StealActionServiceImpl(CharacterConfigMapper characterConfigMapper,
                                  GameCheckService gameCheckService,
                                  ItemCheckModifierService itemCheckModifierService,
                                  GamePlayerMapper gamePlayerMapper,
                                  WorkConfigMapper workConfigMapper,
                                  ShopShelfMapper shopShelfMapper,
                                  ItemConfigMapper itemConfigMapper,
                                  PlayerItemMapper playerItemMapper,
                                  GameItemCardMapper gameItemCardMapper,
                                  ItemDeckService itemDeckService,
                                  PlayerInventoryService playerInventoryService,
                                  PlayerPartnerMapper playerPartnerMapper,
                                  PlayerQuestMapper playerQuestMapper,
                                  PlayerEffectStateMapper playerEffectStateMapper,
                                  StealAttemptRecordMapper stealAttemptRecordMapper,
                                  StealEffectService stealEffectService,
                                  TeamAttributeService teamAttributeService,
                                  PartnerCheckModifierService partnerCheckModifierService,
                                  PartnerSkillRuleService partnerSkillRuleService) {
        this.characterConfigMapper = characterConfigMapper;
        this.gameCheckService = gameCheckService;
        this.itemCheckModifierService = itemCheckModifierService;
        this.gamePlayerMapper = gamePlayerMapper;
        this.workConfigMapper = workConfigMapper;
        this.shopShelfMapper = shopShelfMapper;
        this.itemConfigMapper = itemConfigMapper;
        this.playerItemMapper = playerItemMapper;
        this.gameItemCardMapper = gameItemCardMapper;
        this.itemDeckService = itemDeckService;
        this.playerInventoryService = playerInventoryService;
        this.playerPartnerMapper = playerPartnerMapper;
        this.playerQuestMapper = playerQuestMapper;
        this.playerEffectStateMapper = playerEffectStateMapper;
        this.stealAttemptRecordMapper = stealAttemptRecordMapper;
        this.stealEffectService = stealEffectService;
        this.teamAttributeService = teamAttributeService;
        this.partnerCheckModifierService = partnerCheckModifierService;
        this.partnerSkillRuleService = partnerSkillRuleService;
    }

    @Override
    public StealActionResult steal(GameSession gameSession,
                                   GamePlayer gamePlayer,
                                   Long stateVersion,
                                   Map<String, Object> payload) {
        CharacterConfig characterConfig = requireCharacter(gamePlayer);
        int teamMind = resolveTeamAttribute(gameSession, gamePlayer, characterConfig, "MIND", stateVersion);
        validateUnlocked(teamMind);
        validateStealSocialCost(gamePlayer, characterConfig);

        String targetType = resolveRequiredText(payload, "targetType");
        String attributeType = resolveAttributeType(payload);
        if (TARGET_TYPE_WORK.equals(targetType)) {
            return stealWork(gameSession, gamePlayer, characterConfig, teamMind, attributeType, stateVersion, payload);
        }
        if (TARGET_TYPE_MARKET.equals(targetType)) {
            return stealMarket(gameSession, gamePlayer, characterConfig, teamMind, attributeType, stateVersion, payload);
        }
        if (TARGET_TYPE_PLAYER.equals(targetType)) {
            return stealPlayer(gameSession, gamePlayer, characterConfig, teamMind, attributeType, stateVersion, payload);
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "unknown steal target type");
    }

    private StealActionResult stealWork(GameSession gameSession,
                                        GamePlayer gamePlayer,
                                        CharacterConfig characterConfig,
                                        int teamMind,
                                        String attributeType,
                                        Long stateVersion,
                                        Map<String, Object> payload) {
        if (teamMind > 1) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "team mind is too high to steal work point");
        }
        Long targetCellId = resolveRequiredLong(payload, "targetCellId");
        if (workConfigMapper.selectByCellId(targetCellId) == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target cell is not a work point");
        }
        validateTargetCooldown(gameSession, gamePlayer, TARGET_TYPE_WORK, targetCellId);
        consumeStealSocial(gamePlayer, characterConfig);

        GameCheckResult checkResult = performStealCheck(gameSession, gamePlayer, characterConfig, attributeType, WORK_STEAL_DIFFICULTY, stateVersion);
        boolean success = Boolean.TRUE.equals(checkResult.getCheckLog().getSuccess());
        List<String> logs = new ArrayList<>();
        if (success) {
            int coinsAfter = safeInt(gamePlayer.getCoins()) + WORK_STEAL_REWARD_COINS;
            gamePlayerMapper.updateCoins(gamePlayer.getId(), coinsAfter);
            logs.add("偷窃打工点成功，获得 " + WORK_STEAL_REWARD_COINS + " 金币");
            applyStealSuccessPrestigeBonus(gameSession, gamePlayer, logs);
        } else {
            boolean cancelled = cancelFailurePenaltyIfPossible(
                    gameSession,
                    gamePlayer,
                    characterConfig,
                    stateVersion,
                    payload,
                    logs
            );
            if (!cancelled) {
                applyPenalty(gameSession, gamePlayer, 1);
                logs.add("偷窃打工点失败，被关进监狱并罚 1 回合");
            }
        }
        insertRecord(gameSession, gamePlayer, TARGET_TYPE_WORK, targetCellId, null, REWARD_TYPE_COINS, success);
        return new StealActionResult(success, resolveResultType(success), resolvePenaltyTurns(success, 1, logs), logs);
    }

    private StealActionResult stealMarket(GameSession gameSession,
                                          GamePlayer gamePlayer,
                                          CharacterConfig characterConfig,
                                          int teamMind,
                                          String attributeType,
                                          Long stateVersion,
                                          Map<String, Object> payload) {
        if (teamMind > 1) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "team mind is too high to steal market");
        }
        Long shelfSlotId = resolveRequiredLong(payload, "shelfSlotId");
        ShopShelfItem shelfItem = shopShelfMapper.selectById(shelfSlotId);
        if (shelfItem == null || !gameSession.getId().equals(shelfItem.getGameId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "market item not found");
        }
        validateTargetCooldown(gameSession, gamePlayer, TARGET_TYPE_MARKET, shelfItem.getCellId());
        playerInventoryService.validateCanGainItem(gamePlayer, 1);
        consumeStealSocial(gamePlayer, characterConfig);

        GameCheckResult checkResult = performStealCheck(gameSession, gamePlayer, characterConfig, attributeType, MARKET_STEAL_DIFFICULTY, stateVersion);
        boolean success = Boolean.TRUE.equals(checkResult.getCheckLog().getSuccess());
        List<String> logs = new ArrayList<>();
        if (success) {
            stealShelfItem(gamePlayer, shelfItem);
            logs.add("偷窃集市成功，获得道具：" + shelfItem.getItemName());
            applyStealSuccessPrestigeBonus(gameSession, gamePlayer, logs);
        } else {
            boolean cancelled = cancelFailurePenaltyIfPossible(
                    gameSession,
                    gamePlayer,
                    characterConfig,
                    stateVersion,
                    payload,
                    logs
            );
            if (!cancelled) {
                applyPenalty(gameSession, gamePlayer, 1);
                logs.add("偷窃集市失败，被关进监狱并罚 1 回合");
            }
        }
        insertRecord(gameSession, gamePlayer, TARGET_TYPE_MARKET, shelfItem.getCellId(), null, REWARD_TYPE_ITEM, success);
        return new StealActionResult(success, resolveResultType(success), resolvePenaltyTurns(success, 1, logs), logs);
    }

    private StealActionResult stealPlayer(GameSession gameSession,
                                          GamePlayer gamePlayer,
                                          CharacterConfig characterConfig,
                                          int teamMind,
                                          String attributeType,
                                          Long stateVersion,
                                          Map<String, Object> payload) {
        if (teamMind > 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "team mind is too high to steal player");
        }
        Long targetPlayerId = resolveRequiredLong(payload, "targetPlayerId");
        GamePlayer targetPlayer = gamePlayerMapper.selectById(targetPlayerId);
        if (targetPlayer == null
                || !gameSession.getId().equals(targetPlayer.getGameId())
                || gamePlayer.getId().equals(targetPlayer.getId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target player unavailable");
        }
        if (!gamePlayer.getCurrentCellId().equals(targetPlayer.getCurrentCellId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target player must be in the same cell");
        }
        if (partnerCheckModifierService.isProtectedFromSteal(gameSession.getId(), targetPlayer.getId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target player is protected from steal");
        }
        validateTargetCooldown(gameSession, gamePlayer, TARGET_TYPE_PLAYER, targetPlayerId);
        List<String> logs = new ArrayList<>();
        stealEffectService.applyBeforePlayerStealCheck(
                gameSession,
                gamePlayer,
                targetPlayer,
                stateVersion,
                payload,
                logs
        );
        String rewardType = resolvePlayerRewardType(gameSession, gamePlayer, payload, teamMind);
        validatePlayerRewardAvailable(gamePlayer, targetPlayer, rewardType, payload);
        consumeStealSocial(gamePlayer, characterConfig);

        GameCheckResult attackerCheck = performStealCheck(
                gameSession,
                gamePlayer,
                characterConfig,
                attributeType,
                0,
                stateVersion
        );
        GameCheckResult defenderCheck = gameCheckService.performCheck(new GameCheckCommand(
                gameSession.getId(),
                targetPlayer.getId(),
                targetPlayer.getInitialCharacterId(),
                targetPlayer.getCurrentCellId(),
                stateVersion,
                CheckConstants.CHECK_SOURCE_STEAL_DEFENSE,
                attributeType,
                0,
                0
        ));
        boolean success = attackerCheck.getCheckLog().getFinalValue() > defenderCheck.getCheckLog().getFinalValue();
        int penaltyTurns = teamMind <= -1 ? 3 : 2;
        boolean usingWishBookExtraPartnerSteal = isUsingWishBookExtraPartnerSteal(
                gameSession,
                gamePlayer,
                rewardType
        );
        if (success) {
            applyPlayerStealReward(gamePlayer, targetPlayer, rewardType, payload);
            if (usingWishBookExtraPartnerSteal) {
                logs.add("Wish book effect: used the extra once-per-game partner steal success");
            }
            logs.add("偷窃玩家成功，获得：" + describeReward(rewardType));
            applyStealSuccessPrestigeBonus(gameSession, gamePlayer, logs);
        } else {
            boolean cancelled = cancelFailurePenaltyIfPossible(
                    gameSession,
                    gamePlayer,
                    characterConfig,
                    stateVersion,
                    payload,
                    logs
            );
            if (!cancelled) {
                applyPenalty(gameSession, gamePlayer, penaltyTurns);
                logs.add("偷窃玩家失败，被关进监狱并罚 " + penaltyTurns + " 回合");
            }
        }
        insertRecord(gameSession, gamePlayer, TARGET_TYPE_PLAYER, targetPlayerId, targetPlayerId, rewardType, success);
        return new StealActionResult(success, resolveResultType(success), resolvePenaltyTurns(success, penaltyTurns, logs), logs);
    }

    private void stealShelfItem(GamePlayer gamePlayer, ShopShelfItem shelfItem) {
        PlayerItem playerItem = new PlayerItem();
        playerItem.setGameId(gamePlayer.getGameId());
        playerItem.setPlayerId(gamePlayer.getId());
        playerItem.setItemId(shelfItem.getItemId());
        playerItem.setItemCardId(shelfItem.getItemCardId());
        playerItem.setLocation(ItemConstants.ITEM_LOCATION_HAND);
        playerItemMapper.insert(playerItem);

        if (shelfItem.getItemCardId() != null) {
            gameItemCardMapper.moveShelfCardToPlayer(
                    shelfItem.getItemCardId(),
                    gamePlayer.getId(),
                    playerItem.getId(),
                    ItemConstants.ITEM_LOCATION_HAND
            );
        }

        GameItemCard newItemCard = itemDeckService.drawItemCard(gamePlayer.getGameId());
        if (newItemCard == null || itemConfigMapper.selectById(newItemCard.getItemId()) == null) {
            shopShelfMapper.deleteById(shelfItem.getShelfSlotId());
        } else {
            shopShelfMapper.updateItemId(shelfItem.getShelfSlotId(), newItemCard.getItemId(), newItemCard.getId());
            gameItemCardMapper.moveToShelf(newItemCard.getId(), shelfItem.getShelfSlotId());
        }
    }

    private void applyPlayerStealReward(GamePlayer gamePlayer,
                                        GamePlayer targetPlayer,
                                        String rewardType,
                                        Map<String, Object> payload) {
        if (REWARD_TYPE_COINS.equals(rewardType)) {
            int stolenCoins = Math.min(PLAYER_STEAL_COINS, safeInt(targetPlayer.getCoins()));
            gamePlayerMapper.updateCoins(gamePlayer.getId(), safeInt(gamePlayer.getCoins()) + stolenCoins);
            gamePlayerMapper.updateCoins(targetPlayer.getId(), safeInt(targetPlayer.getCoins()) - stolenCoins);
            return;
        }
        if (REWARD_TYPE_ITEM.equals(rewardType)) {
            playerInventoryService.validateCanGainItem(gamePlayer, 1);
            Long playerItemId = resolveOptionalLong(payload, "playerItemId");
            PlayerItem stolenItem = playerItemMapper.selectStealableItem(
                    targetPlayer.getGameId(),
                    targetPlayer.getId(),
                    playerItemId
            );
            if (stolenItem == null) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target player has no stealable item");
            }
            playerItemMapper.transferOwner(stolenItem.getId(), gamePlayer.getId(), ItemConstants.ITEM_LOCATION_HAND);
            if (stolenItem.getItemCardId() != null) {
                gameItemCardMapper.moveToPlayer(
                        stolenItem.getItemCardId(),
                        gamePlayer.getId(),
                        stolenItem.getId(),
                        ItemConstants.ITEM_LOCATION_HAND
                );
            }
            return;
        }
        if (REWARD_TYPE_PARTNER.equals(rewardType)) {
            Long playerPartnerId = resolveOptionalLong(payload, "playerPartnerId");
            PlayerPartner partner = playerPartnerMapper.selectStealablePartner(
                    targetPlayer.getGameId(),
                    targetPlayer.getId(),
                    playerPartnerId
            );
            if (partner == null) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target player has no stealable partner");
            }
            playerPartnerMapper.transferOwner(partner.getId(), gamePlayer.getId());
            return;
        }
        if (REWARD_TYPE_QUEST.equals(rewardType)) {
            Long questId = resolveOptionalLong(payload, "questId");
            PlayerQuestDetail quest = playerQuestMapper.selectStealableInProgressQuest(
                    targetPlayer.getGameId(),
                    targetPlayer.getId(),
                    questId
            );
            if (quest == null) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target player has no stealable quest");
            }
            playerQuestMapper.updatePlayerId(quest.getPlayerQuestId(), gamePlayer.getId());
            return;
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "unknown reward type");
    }

    private void validatePlayerRewardAvailable(GamePlayer gamePlayer,
                                               GamePlayer targetPlayer,
                                               String rewardType,
                                               Map<String, Object> payload) {
        if (REWARD_TYPE_COINS.equals(rewardType)) {
            if (safeInt(targetPlayer.getCoins()) <= 0) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target player has no coins");
            }
            return;
        }
        if (REWARD_TYPE_ITEM.equals(rewardType)) {
            playerInventoryService.validateCanGainItem(gamePlayer, 1);
            Long playerItemId = resolveOptionalLong(payload, "playerItemId");
            PlayerItem stealableItem = playerItemMapper.selectStealableItem(
                    targetPlayer.getGameId(),
                    targetPlayer.getId(),
                    playerItemId
            );
            if (stealableItem == null) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target player has no stealable item");
            }
            return;
        }
        if (REWARD_TYPE_PARTNER.equals(rewardType)) {
            Long playerPartnerId = resolveOptionalLong(payload, "playerPartnerId");
            PlayerPartner partner = playerPartnerMapper.selectStealablePartner(
                    targetPlayer.getGameId(),
                    targetPlayer.getId(),
                    playerPartnerId
            );
            if (partner == null) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target player has no stealable partner");
            }
            return;
        }
        if (REWARD_TYPE_QUEST.equals(rewardType)) {
            Long questId = resolveOptionalLong(payload, "questId");
            PlayerQuestDetail quest = playerQuestMapper.selectStealableInProgressQuest(
                    targetPlayer.getGameId(),
                    targetPlayer.getId(),
                    questId
            );
            if (quest == null) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target player has no stealable quest");
            }
            int activeQuestCount = playerQuestMapper.countInProgressByGameAndPlayer(
                    gamePlayer.getGameId(),
                    gamePlayer.getId()
            );
            int activeQuestLimit = partnerSkillRuleService.resolveActiveQuestLimit(
                    gamePlayer.getGameId(),
                    gamePlayer.getId()
            );
            if (activeQuestCount >= activeQuestLimit) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "active quest limit reached");
            }
            return;
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "unknown reward type");
    }

    private void validateUnlocked(int teamMind) {
        if (teamMind >= 2) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "team mind must be lower than 2 to steal");
        }
    }

    private void validateStealSocialCost(GamePlayer gamePlayer, CharacterConfig characterConfig) {
        int defaultCost = safeInt(characterConfig.getAttrSocial());
        int actualCost = resolveStealSocialCost(gamePlayer, defaultCost);
        if (gamePlayer.getCurrentSocialPoints() == null || gamePlayer.getCurrentSocialPoints() < actualCost) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "not enough social points to steal");
        }
        if (actualCost == defaultCost && gamePlayer.getCurrentSocialPoints() < defaultCost) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "social points must be full");
        }
    }

    private void validateTargetCooldown(GameSession gameSession,
                                        GamePlayer gamePlayer,
                                        String targetType,
                                        Long targetId) {
        long minTurnSeq = Math.max(1L, safeTurnSeq(gameSession.getCurrentTurnSeq()) - 1L);
        if (stealAttemptRecordMapper.countRecentTargetAttempts(
                gameSession.getId(),
                gamePlayer.getId(),
                targetType,
                targetId,
                minTurnSeq
        ) > 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "cannot steal the same target within two turns");
        }
    }

    private GameCheckResult performStealCheck(GameSession gameSession,
                                              GamePlayer gamePlayer,
                                              CharacterConfig characterConfig,
                                              String attributeType,
                                              int difficulty,
                                              Long stateVersion) {
        return gameCheckService.performCheck(new GameCheckCommand(
                gameSession.getId(),
                gamePlayer.getId(),
                characterConfig.getId(),
                gamePlayer.getCurrentCellId(),
                stateVersion,
                CheckConstants.CHECK_SOURCE_STEAL_ATTACK,
                attributeType,
                difficulty,
                0
        ));
    }

    private int resolveTeamAttribute(GameSession gameSession,
                                     GamePlayer gamePlayer,
                                     CharacterConfig characterConfig,
                                     String attributeType,
                                     Long stateVersion) {
        int base = "MIND".equals(attributeType)
                ? teamAttributeService.resolveLowestMind(
                gameSession.getId(),
                gamePlayer.getId(),
                gamePlayer.getInitialCharacterId()
        )
                : teamAttributeService.resolveBestAttribute(
                gameSession.getId(),
                gamePlayer.getId(),
                gamePlayer.getInitialCharacterId(),
                attributeType
        );
        ItemCheckModifierResult modifiers = itemCheckModifierService.resolveModifiers(new GameCheckCommand(
                gameSession.getId(),
                gamePlayer.getId(),
                gamePlayer.getInitialCharacterId(),
                gamePlayer.getCurrentCellId(),
                stateVersion,
                "ATTRIBUTE_TOTAL",
                attributeType,
                0,
                0
        ), characterConfig);
        return base + modifiers.getAttributeModifier();
    }

    private void consumeStealSocial(GamePlayer gamePlayer, CharacterConfig characterConfig) {
        int cost = resolveStealSocialCost(gamePlayer, safeInt(characterConfig.getAttrSocial()));
        int socialAfter = Math.max(0, safeInt(gamePlayer.getCurrentSocialPoints()) - cost);
        gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), socialAfter);
        gamePlayer.setCurrentSocialPoints(socialAfter);
    }

    private int resolveStealSocialCost(GamePlayer gamePlayer, int defaultCost) {
        return partnerCheckModifierService.resolveStealSocialCost(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                defaultCost
        );
    }

    private void applyPenalty(GameSession gameSession, GamePlayer gamePlayer, int penaltyTurns) {
        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(gameSession.getId());
        effectState.setSourcePlayerId(gamePlayer.getId());
        effectState.setTargetPlayerId(gamePlayer.getId());
        effectState.setSpecialEffectId(EFFECT_STEAL_JAIL_SKIP_TURN);
        effectState.setStatus("ACTIVE");
        effectState.setStartRound(gameSession.getCurrentRound());
        effectState.setStartTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setRemainingTriggerCount(penaltyTurns);
        playerEffectStateMapper.insert(effectState);
    }

    private void insertRecord(GameSession gameSession,
                              GamePlayer gamePlayer,
                              String targetType,
                              Long targetId,
                              Long targetPlayerId,
                              String rewardType,
                              boolean success) {
        StealAttemptRecord record = new StealAttemptRecord();
        record.setGameId(gameSession.getId());
        record.setPlayerId(gamePlayer.getId());
        record.setTargetType(targetType);
        record.setTargetId(targetId);
        record.setTargetPlayerId(targetPlayerId);
        record.setRewardType(rewardType);
        record.setResultType(success ? RECORD_RESULT_SUCCESS : RECORD_RESULT_FAIL);
        record.setRoundNo(gameSession.getCurrentRound());
        record.setTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        stealAttemptRecordMapper.insert(record);
    }

    private String resolvePlayerRewardType(GameSession gameSession,
                                           GamePlayer gamePlayer,
                                           Map<String, Object> payload,
                                           int teamMind) {
        String rewardType = resolveOptionalText(payload, "rewardType");
        if (rewardType == null) {
            rewardType = REWARD_TYPE_COINS;
        }
        if (REWARD_TYPE_PARTNER.equals(rewardType)) {
            if (teamMind > -1) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "team mind must be -1 or lower to steal partner");
            }
            int successfulPartnerSteals = stealAttemptRecordMapper.countSuccessfulPartnerSteals(
                    gameSession.getId(),
                    gamePlayer.getId()
            );
            if (successfulPartnerSteals > 0 && !canUseWishBookExtraPartnerSteal(gameSession, gamePlayer, successfulPartnerSteals)) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "partner steal already succeeded this game");
            }
        }
        if (REWARD_TYPE_QUEST.equals(rewardType)
                && !partnerSkillRuleService.canStealQuest(gameSession.getId(), gamePlayer.getId(), teamMind)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "quest steal is not available");
        }
        return rewardType;
    }

    private boolean isUsingWishBookExtraPartnerSteal(GameSession gameSession,
                                                     GamePlayer gamePlayer,
                                                     String rewardType) {
        return REWARD_TYPE_PARTNER.equals(rewardType)
                && stealAttemptRecordMapper.countSuccessfulPartnerSteals(
                        gameSession.getId(),
                        gamePlayer.getId()
                ) > 0
                && playerItemMapper.countEquippedSpecialEffect(
                        gameSession.getId(),
                        gamePlayer.getId(),
                        EFFECT_WISH_BOOK
                ) > 0;
    }

    private boolean canUseWishBookExtraPartnerSteal(GameSession gameSession,
                                                    GamePlayer gamePlayer,
                                                    int successfulPartnerSteals) {
        if (successfulPartnerSteals >= 2) {
            return false;
        }
        return playerItemMapper.countEquippedSpecialEffect(
                gameSession.getId(),
                gamePlayer.getId(),
                EFFECT_WISH_BOOK
        ) > 0;
    }

    private boolean cancelFailurePenaltyIfPossible(GameSession gameSession,
                                                   GamePlayer thief,
                                                   CharacterConfig characterConfig,
                                                   Long stateVersion,
                                                   Map<String, Object> payload,
                                                   List<String> logs) {
        if (stealEffectService.cancelFailurePenaltyIfRequested(gameSession, thief, payload, logs)) {
            return true;
        }
        if (!partnerSkillRuleService.canTryTrixieStealEscape(gameSession.getId(), thief.getId())) {
            return false;
        }
        GameCheckResult escapeCheck = gameCheckService.performCheck(new GameCheckCommand(
                gameSession.getId(),
                thief.getId(),
                characterConfig.getId(),
                thief.getCurrentCellId(),
                stateVersion,
                CheckConstants.CHECK_SOURCE_STEAL_ESCAPE,
                "SPEED",
                TRIXIE_ESCAPE_DIFFICULTY,
                0
        ));
        if (Boolean.TRUE.equals(escapeCheck.getCheckLog().getSuccess())) {
            logs.add("Trixie escape succeeded: penalty cancelled");
            return true;
        }
        logs.add("Trixie escape failed");
        return false;
    }

    private void applyStealSuccessPrestigeBonus(GameSession gameSession,
                                                GamePlayer gamePlayer,
                                                List<String> logs) {
        int prestigeBonus = partnerSkillRuleService.resolveStealSuccessPrestigeBonus(
                gameSession.getId(),
                gamePlayer.getId()
        );
        if (prestigeBonus <= 0) {
            return;
        }
        int prestigeAfter = safeInt(gamePlayer.getPrestige()) + prestigeBonus;
        gamePlayerMapper.updatePrestige(gamePlayer.getId(), prestigeAfter);
        gamePlayer.setPrestige(prestigeAfter);
        logs.add("Sunset Shimmer effect: gained " + prestigeBonus + " prestige");
    }

    private CharacterConfig requireCharacter(GamePlayer gamePlayer) {
        CharacterConfig characterConfig = characterConfigMapper.selectById(gamePlayer.getInitialCharacterId());
        if (characterConfig == null) {
            throw new BusinessException(ErrorCode.CHARACTER_NOT_FOUND);
        }
        return characterConfig;
    }

    private String resolveAttributeType(Map<String, Object> payload) {
        String attributeType = resolveRequiredText(payload, "attributeType");
        return switch (attributeType) {
            case "STRENGTH", "SPEED", "SOCIAL", "CHARM", "MAGIC", "MIND" -> attributeType;
            default -> throw new BusinessException(ErrorCode.PARAM_INVALID, "unknown attribute type");
        };
    }

    private String resolveRequiredText(Map<String, Object> payload, String key) {
        String value = resolveOptionalText(payload, key);
        if (value == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "missing " + key);
        }
        return value;
    }

    private String resolveOptionalText(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            return null;
        }
        Object rawValue = payload.get(key);
        if (rawValue == null) {
            return null;
        }
        String value = rawValue.toString().trim();
        return value.isEmpty() ? null : value.toUpperCase(Locale.ROOT);
    }

    private Long resolveRequiredLong(Map<String, Object> payload, String key) {
        Long value = resolveOptionalLong(payload, key);
        if (value == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "missing " + key);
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
                throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid " + key);
            }
        }
        return null;
    }

    private String resolveResultType(boolean success) {
        return success ? GameConstants.RESULT_TYPE_STEAL_SUCCESS : GameConstants.RESULT_TYPE_STEAL_FAIL;
    }

    private int resolvePenaltyTurns(boolean success, int defaultPenaltyTurns, List<String> logs) {
        if (success) {
            return 0;
        }
        for (String log : logs) {
            if (log != null && (log.contains("面具")
                    || log.contains("penalty cancelled")
                    || log.contains("escape succeeded"))) {
                return 0;
            }
        }
        return defaultPenaltyTurns;
    }

    private String describeReward(String rewardType) {
        if (REWARD_TYPE_COINS.equals(rewardType)) {
            return PLAYER_STEAL_COINS + " 金币";
        }
        if (REWARD_TYPE_ITEM.equals(rewardType)) {
            return "一件道具";
        }
        if (REWARD_TYPE_PARTNER.equals(rewardType)) {
            return "一个伙伴";
        }
        if (REWARD_TYPE_QUEST.equals(rewardType)) {
            return "一个任务";
        }
        return rewardType;
    }

    private long safeTurnSeq(Long currentTurnSeq) {
        return currentTurnSeq == null || currentTurnSeq < 1 ? 1L : currentTurnSeq;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

}
