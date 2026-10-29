package com.ariaplume.es.partner.service.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.history.service.GameHistoryService;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.entity.MapEdge;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.map.mapper.MapEdgeMapper;
import com.ariaplume.es.partner.constant.PartnerConstants;
import com.ariaplume.es.partner.constant.PartnerSkillEffectIds;
import com.ariaplume.es.partner.entity.GamePartnerCard;
import com.ariaplume.es.partner.entity.PartnerConfig;
import com.ariaplume.es.partner.entity.PlayerPartner;
import com.ariaplume.es.partner.entity.PlayerPartnerDetail;
import com.ariaplume.es.partner.mapper.GamePartnerCardMapper;
import com.ariaplume.es.partner.mapper.PartnerConfigMapper;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.partner.service.PartnerActiveSkillService;
import com.ariaplume.es.partner.service.result.PartnerSkillActionResult;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.service.QuestActionService;
import com.ariaplume.es.quest.service.result.QuestAcceptResult;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import com.ariaplume.es.rule.check.GameCheckService;
import com.ariaplume.es.rule.check.constant.CheckConstants;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.rule.check.util.CheckPayloadOptions;
import com.ariaplume.es.rule.check.vo.GameCheckResult;
import com.ariaplume.es.rule.prestige.EquivalentPrestigeService;
import com.ariaplume.es.shop.entity.GameItemCard;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import com.ariaplume.es.shop.service.ItemDeckService;
import com.ariaplume.es.shop.service.PlayerInventoryService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class PartnerActiveSkillServiceImpl implements PartnerActiveSkillService {

    private static final int MUSIC_SKILL_SOCIAL_COST = 2;
    private static final int COCO_COIN_COST = 1;
    private static final int RAINBOW_GAP_JUMP_SPEED_COST = 3;
    private static final int RARITY_BASE_SOCIAL_COST = 3;
    private static final int RARITY_COCO_BOND_SOCIAL_COST_REDUCTION = 1;
    private static final int SUNSET_DISMISS_TWILIGHT_PRESTIGE_REWARD = 8;
    private static final int HIGH_EQUIVALENT_PRESTIGE_THRESHOLD = 10;
    private static final int THORAX_BASE_DRAW_COUNT = 3;
    private static final int DJ_DIFFICULTY = 8;
    private static final int DJ_REWARD_COINS = 2;
    private static final int OCTAVIA_DIFFICULTY = 10;
    private static final int OCTAVIA_REWARD_PRESTIGE = 1;
    private static final int RARITY_DIFFICULTY = 10;
    private static final String SKILL_TYPE_BOND = "BOND";
    private static final String SKILL_TYPE_NORMAL = "NORMAL";
    private static final String PARTNER_DJ = "DJ_PON3";
    private static final String PARTNER_OCTAVIA = "OCTAVIA";
    private static final String PARTNER_COCO = "COCO_POMMEL";
    private static final String PARTNER_FLURRY = "FLURRY_HEART";
    private static final String PARTNER_RAINBOW = "RAINBOW_DASH";
    private static final String PARTNER_RARITY = "RARITY";
    private static final String PARTNER_SCOOTALOO = "SCOOTALOO";
    private static final String PARTNER_STARLIGHT = "STARLIGHT_GLIMMER";
    private static final String PARTNER_SUNSET = "SUNSET_SHIMMER";
    private static final String PARTNER_TWILIGHT = "TWILIGHT_SPARKLE";
    private static final String PARTNER_APPLE_BLOOM = "APPLE_BLOOM";
    private static final String PARTNER_COZY = "COZY_GLOW";
    private static final String PARTNER_THORAX = "THORAX";
    private static final String PARTNER_TRIXIE = "TRIXIE";
    private static final String GAP_EDGE_TYPE = "GAP";
    private static final String FASHION_SHOP_TAG = "FASHION_SHOP";
    private static final String CHECK_SOURCE_RARITY_SKILL = "PARTNER_RARITY_SKILL";
    private static final String EFFECT_COCO_CHARM = "COCO_NEXT_CHECK_ATTRIBUTE_CHARM";
    private static final String EFFECT_COCO_MIND = "COCO_NEXT_CHECK_ATTRIBUTE_MIND";
    private static final String EFFECT_FLURRY_USED_THIS_TURN = "PARTNER_SKILL_USED_FLURRY_AUTO_ACCEPT_QUEST";
    private static final String SUNSET_OPTION_DISMISS_TWILIGHT = "DISMISS_TWILIGHT";
    private static final String SUNSET_OPTION_M6_MEMBER = "M6_MEMBER";

    private final PartnerSkillMapper partnerSkillMapper;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final PlayerQuestMapper playerQuestMapper;
    private final PlayerEffectStateMapper playerEffectStateMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final GameCheckService gameCheckService;
    private final QuestActionService questActionService;
    private final QuestTriggerService questTriggerService;
    private final GameSettlementService gameSettlementService;
    private final MapCellMapper mapCellMapper;
    private final MapEdgeMapper mapEdgeMapper;
    private final GameHistoryService gameHistoryService;
    private final ItemDeckService itemDeckService;
    private final GameItemCardMapper gameItemCardMapper;
    private final PlayerItemMapper playerItemMapper;
    private final ItemConfigMapper itemConfigMapper;
    private final PlayerInventoryService playerInventoryService;
    private final GamePartnerCardMapper gamePartnerCardMapper;
    private final PartnerConfigMapper partnerConfigMapper;
    private final EquivalentPrestigeService equivalentPrestigeService;

    public PartnerActiveSkillServiceImpl(PartnerSkillMapper partnerSkillMapper,
                                         PlayerPartnerMapper playerPartnerMapper,
                                         PlayerQuestMapper playerQuestMapper,
                                         PlayerEffectStateMapper playerEffectStateMapper,
                                         GamePlayerMapper gamePlayerMapper,
                                         GameCheckService gameCheckService,
                                         QuestActionService questActionService,
                                         QuestTriggerService questTriggerService,
                                         GameSettlementService gameSettlementService,
                                         MapCellMapper mapCellMapper,
                                         MapEdgeMapper mapEdgeMapper,
                                         GameHistoryService gameHistoryService,
                                         ItemDeckService itemDeckService,
                                         GameItemCardMapper gameItemCardMapper,
                                         PlayerItemMapper playerItemMapper,
                                         ItemConfigMapper itemConfigMapper,
                                         PlayerInventoryService playerInventoryService,
                                         GamePartnerCardMapper gamePartnerCardMapper,
                                         PartnerConfigMapper partnerConfigMapper,
                                         EquivalentPrestigeService equivalentPrestigeService) {
        this.partnerSkillMapper = partnerSkillMapper;
        this.playerPartnerMapper = playerPartnerMapper;
        this.playerQuestMapper = playerQuestMapper;
        this.playerEffectStateMapper = playerEffectStateMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.gameCheckService = gameCheckService;
        this.questActionService = questActionService;
        this.questTriggerService = questTriggerService;
        this.gameSettlementService = gameSettlementService;
        this.mapCellMapper = mapCellMapper;
        this.mapEdgeMapper = mapEdgeMapper;
        this.gameHistoryService = gameHistoryService;
        this.itemDeckService = itemDeckService;
        this.gameItemCardMapper = gameItemCardMapper;
        this.playerItemMapper = playerItemMapper;
        this.itemConfigMapper = itemConfigMapper;
        this.playerInventoryService = playerInventoryService;
        this.gamePartnerCardMapper = gamePartnerCardMapper;
        this.partnerConfigMapper = partnerConfigMapper;
        this.equivalentPrestigeService = equivalentPrestigeService;
    }

    @Override
    public boolean hasAvailableActiveSkill(Long gameId, Long playerId) {
        return hasEffect(gameId, playerId, PartnerSkillEffectIds.DJ_BUILDING_CHARM_CHECK_GAIN_COINS)
                || hasEffect(gameId, playerId, PartnerSkillEffectIds.OCTAVIA_BUILDING_MIND_CHECK_GAIN_PRESTIGE)
                || hasEffect(gameId, playerId, PartnerSkillEffectIds.COCO_NEXT_CHECK_CHARM_OR_MIND)
                || hasEffect(gameId, playerId, PartnerSkillEffectIds.FLURRY_AUTO_ACCEPT_QUEST_IF_EMPTY_ONCE_PER_TURN)
                || hasEffect(gameId, playerId, PartnerSkillEffectIds.RAINBOW_SONIC_RAINBOOM_GAP_JUMP)
                || hasEffect(gameId, playerId, PartnerSkillEffectIds.RARITY_FASHION_DESIGN_DRAW_FASHION)
                || hasEffect(gameId, playerId, PartnerSkillEffectIds.STARLIGHT_REWRITE_HISTORY_CHOOSE_BOND_TARGET)
                || hasEffect(gameId, playerId, PartnerSkillEffectIds.SUNSET_MASTER_SISTER_CHOICE)
                || hasEffect(gameId, playerId, PartnerSkillEffectIds.APPLE_BLOOM_COPY_PARTNER_ACTIVE_SKILL)
                || hasEffect(gameId, playerId, PartnerSkillEffectIds.COZY_FREE_HELL_RECRUIT_VILLAIN)
                || hasEffect(gameId, playerId, PartnerSkillEffectIds.THORAX_REPLACE_SELF_WITH_DRAWN_PARTNER)
                || (hasEffect(gameId, playerId, PartnerSkillEffectIds.BOND_RAINBOW_SCOOTALOO_SPEED_TO_SOCIAL)
                && partnerSkillMapper.countActivePlayerPartnerByCode(gameId, playerId, PARTNER_SCOOTALOO) > 0);
    }

    @Override
    public PartnerSkillActionResult useSkill(GameSession gameSession,
                                             GamePlayer gamePlayer,
                                             Long stateVersion,
                                             Map<String, Object> payload) {
        String partnerCode = resolvePartnerCode(payload);
        String skillType = resolveSkillType(payload);
        int skillSlot = resolveSkillSlot(payload);
        String effectId = resolveEffectId(partnerCode, skillType, skillSlot);
        requireActiveSkill(gameSession.getId(), gamePlayer.getId(), partnerCode, effectId);

        return switch (effectId) {
            case PartnerSkillEffectIds.DJ_BUILDING_CHARM_CHECK_GAIN_COINS ->
                    useDjSkill(gameSession, gamePlayer, stateVersion, payload);
            case PartnerSkillEffectIds.OCTAVIA_BUILDING_MIND_CHECK_GAIN_PRESTIGE ->
                    useOctaviaSkill(gameSession, gamePlayer, stateVersion, payload);
            case PartnerSkillEffectIds.COCO_NEXT_CHECK_CHARM_OR_MIND ->
                    useCocoSkill(gameSession, gamePlayer, payload);
            case PartnerSkillEffectIds.FLURRY_AUTO_ACCEPT_QUEST_IF_EMPTY_ONCE_PER_TURN ->
                    useFlurrySkill(gameSession, gamePlayer);
            case PartnerSkillEffectIds.RAINBOW_SONIC_RAINBOOM_GAP_JUMP ->
                    useRainbowGapJumpSkill(gameSession, gamePlayer, stateVersion, payload);
            case PartnerSkillEffectIds.RARITY_FASHION_DESIGN_DRAW_FASHION ->
                    useRarityFashionSkill(gameSession, gamePlayer, stateVersion, payload);
            case PartnerSkillEffectIds.BOND_RAINBOW_SCOOTALOO_SPEED_TO_SOCIAL ->
                    useRainbowBondSkill(gameSession, gamePlayer, payload);
            case PartnerSkillEffectIds.STARLIGHT_REWRITE_HISTORY_CHOOSE_BOND_TARGET ->
                    useStarlightRewriteHistorySkill(gameSession, gamePlayer, payload);
            case PartnerSkillEffectIds.SUNSET_MASTER_SISTER_CHOICE ->
                    useSunsetMasterSisterSkill(gameSession, gamePlayer, stateVersion, payload);
            case PartnerSkillEffectIds.APPLE_BLOOM_COPY_PARTNER_ACTIVE_SKILL ->
                    useAppleBloomCopySkill(gameSession, gamePlayer, stateVersion, payload);
            case PartnerSkillEffectIds.COZY_FREE_HELL_RECRUIT_VILLAIN ->
                    useCozyFreeVillainSkill(gameSession, gamePlayer, payload);
            case PartnerSkillEffectIds.THORAX_REPLACE_SELF_WITH_DRAWN_PARTNER ->
                    useThoraxReplaceSelfSkill(gameSession, gamePlayer, payload);
            default -> throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "partner skill is not implemented");
        };
    }

    private PartnerSkillActionResult useDjSkill(GameSession gameSession,
                                                GamePlayer gamePlayer,
                                                Long stateVersion,
                                                Map<String, Object> payload) {
        requireSocial(gamePlayer, MUSIC_SKILL_SOCIAL_COST);
        int socialAfter = safeInt(gamePlayer.getCurrentSocialPoints()) - MUSIC_SKILL_SOCIAL_COST;
        gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), socialAfter);
        gamePlayer.setCurrentSocialPoints(socialAfter);

        GameCheckResult checkResult = performSkillCheck(
                gameSession,
                gamePlayer,
                stateVersion,
                "CHARM",
                DJ_DIFFICULTY,
                payload
        );
        int socialAfterCheck = resolveCurrentSocial(gamePlayer.getId(), socialAfter);
        gamePlayer.setCurrentSocialPoints(socialAfterCheck);
        List<String> logs = new ArrayList<>();
        int coinsAfter = safeInt(gamePlayer.getCoins());
        if (Boolean.TRUE.equals(checkResult.getCheckLog().getSuccess())) {
            coinsAfter += DJ_REWARD_COINS;
            gamePlayerMapper.updateCoins(gamePlayer.getId(), coinsAfter);
            gamePlayer.setCoins(coinsAfter);
            logs.add("DJ skill succeeded: gained " + DJ_REWARD_COINS + " coins");
        } else {
            logs.add("DJ skill failed");
        }
        return new PartnerSkillActionResult(
                coinsAfter,
                safeInt(gamePlayer.getPrestige()),
                socialAfterCheck,
                checkResult.getCheckLog(),
                List.of(),
                logs
        );
    }

    private PartnerSkillActionResult useOctaviaSkill(GameSession gameSession,
                                                     GamePlayer gamePlayer,
                                                     Long stateVersion,
                                                     Map<String, Object> payload) {
        requireSocial(gamePlayer, MUSIC_SKILL_SOCIAL_COST);
        int socialAfter = safeInt(gamePlayer.getCurrentSocialPoints()) - MUSIC_SKILL_SOCIAL_COST;
        gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), socialAfter);
        gamePlayer.setCurrentSocialPoints(socialAfter);

        GameCheckResult checkResult = performSkillCheck(
                gameSession,
                gamePlayer,
                stateVersion,
                "MIND",
                OCTAVIA_DIFFICULTY,
                payload
        );
        int socialAfterCheck = resolveCurrentSocial(gamePlayer.getId(), socialAfter);
        gamePlayer.setCurrentSocialPoints(socialAfterCheck);
        List<String> logs = new ArrayList<>();
        int prestigeAfter = safeInt(gamePlayer.getPrestige());
        if (Boolean.TRUE.equals(checkResult.getCheckLog().getSuccess())) {
            prestigeAfter += OCTAVIA_REWARD_PRESTIGE;
            gamePlayerMapper.updatePrestige(gamePlayer.getId(), prestigeAfter);
            gamePlayer.setPrestige(prestigeAfter);
            logs.add("Octavia skill succeeded: gained " + OCTAVIA_REWARD_PRESTIGE + " prestige");
            String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                    gameSession.getId(),
                    gamePlayer,
                    prestigeAfter,
                    stateVersion
            );
            if (finishMessage != null) {
                logs.add(finishMessage);
            }
        } else {
            logs.add("Octavia skill failed");
        }
        return new PartnerSkillActionResult(
                safeInt(gamePlayer.getCoins()),
                prestigeAfter,
                socialAfterCheck,
                checkResult.getCheckLog(),
                List.of(),
                logs
        );
    }

    private PartnerSkillActionResult useCocoSkill(GameSession gameSession,
                                                  GamePlayer gamePlayer,
                                                  Map<String, Object> payload) {
        if (safeInt(gamePlayer.getCoins()) < COCO_COIN_COST) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "not enough coins");
        }
        String attributeType = resolveCocoAttribute(payload);
        int coinsAfter = safeInt(gamePlayer.getCoins()) - COCO_COIN_COST;
        gamePlayerMapper.updateCoins(gamePlayer.getId(), coinsAfter);
        gamePlayer.setCoins(coinsAfter);
        insertPlayerEffect(
                gameSession,
                gamePlayer,
                "CHARM".equals(attributeType) ? EFFECT_COCO_CHARM : EFFECT_COCO_MIND,
                null,
                1
        );
        return new PartnerSkillActionResult(
                coinsAfter,
                safeInt(gamePlayer.getPrestige()),
                safeInt(gamePlayer.getCurrentSocialPoints()),
                null,
                List.of(),
                List.of("Coco Pommel skill prepared: next check uses " + attributeType)
        );
    }

    private PartnerSkillActionResult useFlurrySkill(GameSession gameSession,
                                                    GamePlayer gamePlayer) {
        if (hasActiveEffect(gameSession.getId(), gamePlayer.getId(), EFFECT_FLURRY_USED_THIS_TURN)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "Flurry Heart skill already used this turn");
        }
        if (playerQuestMapper.countInProgressByGameAndPlayer(gameSession.getId(), gamePlayer.getId()) > 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "active quest list is not empty");
        }
        QuestAcceptResult acceptResult = questActionService.acceptFirstAvailableQuestIfPossible(
                gameSession.getId(),
                gamePlayer
        );
        insertPlayerEffect(
                gameSession,
                gamePlayer,
                EFFECT_FLURRY_USED_THIS_TURN,
                safeTurnSeq(gameSession.getCurrentTurnSeq()),
                1
        );
        if (acceptResult == null) {
            return new PartnerSkillActionResult(
                    safeInt(gamePlayer.getCoins()),
                    safeInt(gamePlayer.getPrestige()),
                    safeInt(gamePlayer.getCurrentSocialPoints()),
                    null,
                    List.of(),
                    List.of("Flurry Heart skill used: no public quest is available")
            );
        }
        QuestUpdateVO questUpdate = acceptResult.getQuestUpdate();
        return new PartnerSkillActionResult(
                safeInt(gamePlayer.getCoins()),
                safeInt(gamePlayer.getPrestige()),
                safeInt(gamePlayer.getCurrentSocialPoints()),
                null,
                List.of(questUpdate),
                List.of("Flurry Heart skill: " + acceptResult.getMessage())
        );
    }

    private PartnerSkillActionResult useRainbowGapJumpSkill(GameSession gameSession,
                                                            GamePlayer gamePlayer,
                                                            Long stateVersion,
                                                            Map<String, Object> payload) {
        Long targetCellId = resolveRequiredLong(payload, "targetCellId");
        if (safeInt(gamePlayer.getCurrentSpeedPoints()) < RAINBOW_GAP_JUMP_SPEED_COST) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "not enough speed points");
        }
        MapCell targetCell = mapCellMapper.selectById(targetCellId);
        if (targetCell == null || !gameSession.getMapConfigId().equals(targetCell.getMapId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid targetCellId");
        }
        MapEdge edge = mapEdgeMapper.selectBetweenCells(
                gameSession.getMapConfigId(),
                gamePlayer.getCurrentCellId(),
                targetCellId
        );
        if (edge == null || !GAP_EDGE_TYPE.equals(edge.getEdgeType())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target is not across a gap");
        }

        Long fromCellId = gamePlayer.getCurrentCellId();
        int speedAfter = safeInt(gamePlayer.getCurrentSpeedPoints()) - RAINBOW_GAP_JUMP_SPEED_COST;
        gamePlayerMapper.updateCurrentCellAndSpeedPoints(gamePlayer.getId(), targetCellId, speedAfter);
        gamePlayer.setCurrentCellId(targetCellId);
        gamePlayer.setCurrentSpeedPoints(speedAfter);
        gameHistoryService.recordArriveCell(gameSession, gamePlayer, targetCell, stateVersion);

        QuestTriggerResult arrivalResult = questTriggerService.triggerArrivalQuestPoint(
                gameSession,
                gamePlayer,
                targetCellId,
                stateVersion
        );
        List<String> logs = new ArrayList<>();
        logs.add("Rainbow Dash sonic rainboom: jumped from cell " + fromCellId + " to " + targetCellId);
        logs.addAll(arrivalResult.getLogs());
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameSession.getId(),
                gamePlayerMapper.selectById(gamePlayer.getId()),
                arrivalResult.getPrestigeAfter(),
                stateVersion
        );
        if (finishMessage != null) {
            logs.add(finishMessage);
        }

        return new PartnerSkillActionResult(
                safeInt(gamePlayer.getCoins()),
                arrivalResult.getPrestigeAfter(),
                safeInt(gamePlayer.getCurrentSocialPoints()),
                null,
                arrivalResult.getQuestUpdates(),
                logs
        );
    }

    private PartnerSkillActionResult useRarityFashionSkill(GameSession gameSession,
                                                           GamePlayer gamePlayer,
                                                           Long stateVersion,
                                                           Map<String, Object> payload) {
        MapCell currentCell = mapCellMapper.selectById(gamePlayer.getCurrentCellId());
        if (!hasInteractionTag(currentCell, FASHION_SHOP_TAG)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "current cell is not the fashion shop");
        }
        playerInventoryService.validateCanGainItem(gamePlayer, 1);
        int socialCost = resolveRarityFashionSocialCost(gameSession.getId(), gamePlayer.getId());
        requireSocial(gamePlayer, socialCost);
        int socialAfter = safeInt(gamePlayer.getCurrentSocialPoints()) - socialCost;
        gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), socialAfter);
        gamePlayer.setCurrentSocialPoints(socialAfter);

        GameCheckResult checkResult = gameCheckService.performCheck(new GameCheckCommand(
                gameSession.getId(),
                gamePlayer.getId(),
                gamePlayer.getInitialCharacterId(),
                gamePlayer.getCurrentCellId(),
                stateVersion,
                CHECK_SOURCE_RARITY_SKILL,
                "CHARM",
                RARITY_DIFFICULTY,
                0
        ).withSweetiePaidRerollIfNeeded(CheckPayloadOptions.sweetiePaidRerollIfNeeded(payload)
                && socialAfter >= 1));

        int socialAfterCheck = resolveCurrentSocial(gamePlayer.getId(), socialAfter);
        gamePlayer.setCurrentSocialPoints(socialAfterCheck);
        List<String> logs = new ArrayList<>();
        if (!Boolean.TRUE.equals(checkResult.getCheckLog().getSuccess())) {
            logs.add("Rarity fashion design failed");
            return new PartnerSkillActionResult(
                    safeInt(gamePlayer.getCoins()),
                    safeInt(gamePlayer.getPrestige()),
                    socialAfterCheck,
                    checkResult.getCheckLog(),
                    List.of(),
                    logs
            );
        }

        GameItemCard card = itemDeckService.drawItemCard(gameSession.getId());
        if (card == null) {
            logs.add("Rarity fashion design succeeded, but item deck is empty");
            return new PartnerSkillActionResult(
                    safeInt(gamePlayer.getCoins()),
                    safeInt(gamePlayer.getPrestige()),
                    socialAfterCheck,
                    checkResult.getCheckLog(),
                    List.of(),
                    logs
            );
        }
        ItemConfig itemConfig = itemConfigMapper.selectById(card.getItemId());
        if (itemConfig == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "drawn item config is not available");
        }
        PlayerItem playerItem = new PlayerItem();
        playerItem.setGameId(gameSession.getId());
        playerItem.setPlayerId(gamePlayer.getId());
        playerItem.setItemId(card.getItemId());
        playerItem.setItemCardId(card.getId());
        playerItem.setLocation(ItemConstants.ITEM_LOCATION_HAND);
        playerItem.setSourceTag(ItemConstants.ITEM_SOURCE_TAG_PARTNER_RARITY_FASHION);
        playerItemMapper.insert(playerItem);
        gameItemCardMapper.moveToPlayer(
                card.getId(),
                gamePlayer.getId(),
                playerItem.getId(),
                ItemConstants.ITEM_LOCATION_HAND
        );
        logs.add("Rarity fashion design succeeded: gained fashion item " + itemConfig.getItemName());
        return new PartnerSkillActionResult(
                safeInt(gamePlayer.getCoins()),
                safeInt(gamePlayer.getPrestige()),
                socialAfterCheck,
                checkResult.getCheckLog(),
                List.of(),
                logs
        );
    }

    private PartnerSkillActionResult useRainbowBondSkill(GameSession gameSession,
                                                         GamePlayer gamePlayer,
                                                         Map<String, Object> payload) {
        if (partnerSkillMapper.countActivePlayerPartnerByCode(
                gameSession.getId(),
                gamePlayer.getId(),
                PARTNER_SCOOTALOO
        ) <= 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "Scootaloo is required");
        }
        int currentSpeed = safeInt(gamePlayer.getCurrentSpeedPoints());
        if (currentSpeed <= 0) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "not enough speed points");
        }
        int amount = resolveTransferAmount(payload, currentSpeed);
        int speedAfter = currentSpeed - amount;
        int socialAfter = safeInt(gamePlayer.getCurrentSocialPoints()) + amount;
        gamePlayerMapper.updateTurnResourcePoints(gamePlayer.getId(), speedAfter, socialAfter);
        gamePlayer.setCurrentSpeedPoints(speedAfter);
        gamePlayer.setCurrentSocialPoints(socialAfter);
        return new PartnerSkillActionResult(
                safeInt(gamePlayer.getCoins()),
                safeInt(gamePlayer.getPrestige()),
                socialAfter,
                null,
                List.of(),
                List.of("Rainbow Dash bond skill: converted " + amount + " speed point(s) to social point(s)")
        );
    }

    private PartnerSkillActionResult useStarlightRewriteHistorySkill(GameSession gameSession,
                                                                     GamePlayer gamePlayer,
                                                                     Map<String, Object> payload) {
        if (playerEffectStateMapper.countByTargetAndEffect(
                gameSession.getId(),
                gamePlayer.getId(),
                PartnerSkillEffectIds.STARLIGHT_REWRITE_HISTORY_CHOOSE_BOND_TARGET
        ) > 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "Starlight Glimmer skill already used in this game");
        }
        String targetPartnerCode = resolveText(payload, "targetPartnerCode");
        if (targetPartnerCode == null || PARTNER_STARLIGHT.equals(targetPartnerCode)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "targetPartnerCode is invalid");
        }
        PlayerPartnerDetail targetPartner = requireActiveOwnedPartner(
                gameSession.getId(),
                gamePlayer.getId(),
                targetPartnerCode
        );
        insertPlayerEffect(
                gameSession,
                gamePlayer,
                PartnerSkillEffectIds.STARLIGHT_REWRITE_HISTORY_CHOOSE_BOND_TARGET,
                null,
                null
        );
        insertPlayerEffect(
                gameSession,
                gamePlayer,
                PartnerSkillEffectIds.STARLIGHT_REWRITE_HISTORY_BOND_OWNER_PREFIX + targetPartner.getPartnerCode(),
                null,
                null
        );
        return new PartnerSkillActionResult(
                safeInt(gamePlayer.getCoins()),
                safeInt(gamePlayer.getPrestige()),
                safeInt(gamePlayer.getCurrentSocialPoints()),
                null,
                List.of(),
                List.of("Starlight Glimmer rewrote history: she now counts as a bond object for "
                        + targetPartner.getPartnerName())
        );
    }

    private PartnerSkillActionResult useSunsetMasterSisterSkill(GameSession gameSession,
                                                               GamePlayer gamePlayer,
                                                               Long stateVersion,
                                                               Map<String, Object> payload) {
        if (playerEffectStateMapper.countByTargetAndEffect(
                gameSession.getId(),
                gamePlayer.getId(),
                PartnerSkillEffectIds.SUNSET_MASTER_SISTER_CHOICE
        ) > 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "Sunset Shimmer bond choice already used in this game");
        }
        PlayerPartnerDetail twilight = requireActiveOwnedPartner(
                gameSession.getId(),
                gamePlayer.getId(),
                PARTNER_TWILIGHT
        );
        String option = resolveText(payload, "option");
        if (option == null) {
            option = SUNSET_OPTION_M6_MEMBER;
        }
        if (!SUNSET_OPTION_DISMISS_TWILIGHT.equals(option) && !SUNSET_OPTION_M6_MEMBER.equals(option)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "option must be M6_MEMBER or DISMISS_TWILIGHT");
        }
        insertPlayerEffect(
                gameSession,
                gamePlayer,
                PartnerSkillEffectIds.SUNSET_MASTER_SISTER_CHOICE,
                null,
                null
        );
        if (SUNSET_OPTION_DISMISS_TWILIGHT.equals(option)) {
            playerPartnerMapper.updateStatus(twilight.getPlayerPartnerId(), PartnerConstants.PARTNER_STATUS_DISMISSED);
            gamePartnerCardMapper.movePlayerCardToDeck(twilight.getPlayerPartnerId());
            int prestigeAfter = safeInt(gamePlayer.getPrestige()) + SUNSET_DISMISS_TWILIGHT_PRESTIGE_REWARD;
            gamePlayerMapper.updatePrestige(gamePlayer.getId(), prestigeAfter);
            gamePlayer.setPrestige(prestigeAfter);
            List<String> logs = new ArrayList<>();
            logs.add("Sunset Shimmer bond choice: dismissed Twilight Sparkle and gained "
                    + SUNSET_DISMISS_TWILIGHT_PRESTIGE_REWARD + " prestige");
            String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                    gameSession.getId(),
                    gamePlayer,
                    prestigeAfter,
                    stateVersion
            );
            if (finishMessage != null) {
                logs.add(finishMessage);
            }
            return new PartnerSkillActionResult(
                    safeInt(gamePlayer.getCoins()),
                    prestigeAfter,
                    safeInt(gamePlayer.getCurrentSocialPoints()),
                    null,
                    List.of(),
                    logs
            );
        }
        insertPlayerEffect(
                gameSession,
                gamePlayer,
                PartnerSkillEffectIds.SUNSET_COUNTS_AS_M6_MEMBER,
                null,
                null
        );
        return new PartnerSkillActionResult(
                safeInt(gamePlayer.getCoins()),
                safeInt(gamePlayer.getPrestige()),
                safeInt(gamePlayer.getCurrentSocialPoints()),
                null,
                List.of(),
                List.of("Sunset Shimmer bond choice: Sunset now counts as one M6 member for bond checks")
        );
    }

    private PartnerSkillActionResult useAppleBloomCopySkill(GameSession gameSession,
                                                            GamePlayer gamePlayer,
                                                            Long stateVersion,
                                                            Map<String, Object> payload) {
        if (playerEffectStateMapper.countByTargetAndEffect(
                gameSession.getId(),
                gamePlayer.getId(),
                PartnerSkillEffectIds.APPLE_BLOOM_COPY_USED
        ) > 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "Apple Bloom copy skill already used in this game");
        }
        Long targetPlayerId = resolveOptionalLong(payload, "targetPlayerId");
        if (targetPlayerId == null) {
            targetPlayerId = gamePlayer.getId();
        }
        GamePlayer targetPlayer = gamePlayerMapper.selectById(targetPlayerId);
        if (targetPlayer == null || !gameSession.getId().equals(targetPlayer.getGameId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "targetPlayerId is invalid");
        }
        String targetPartnerCode = resolveText(payload, "targetPartnerCode");
        if (targetPartnerCode == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "targetPartnerCode is required");
        }
        PlayerPartnerDetail targetPartner = requireActiveOwnedPartner(
                gameSession.getId(),
                targetPlayerId,
                targetPartnerCode
        );
        if (PartnerConstants.PARTNER_TYPE_VILLAIN.equals(targetPartner.getPartnerType())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "Apple Bloom cannot copy villain skills");
        }
        String targetSkillType = resolveText(payload, "targetSkillType");
        if (targetSkillType == null) {
            targetSkillType = SKILL_TYPE_NORMAL;
        }
        int targetSkillSlot = resolveTargetSkillSlot(payload);
        String copiedEffectId = resolveEffectId(targetPartnerCode, targetSkillType, targetSkillSlot);
        if (partnerSkillMapper.countActivePlayerEffect(targetPlayer.getGameId(), targetPlayerId, copiedEffectId) <= 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target partner skill is not available");
        }
        PartnerSkillActionResult result = useCopiedActiveSkill(
                copiedEffectId,
                gameSession,
                gamePlayer,
                stateVersion,
                payload
        );
        insertPlayerEffect(
                gameSession,
                gamePlayer,
                PartnerSkillEffectIds.APPLE_BLOOM_COPY_USED,
                null,
                null
        );
        List<String> logs = new ArrayList<>(result.getLogs());
        logs.add("Apple Bloom copied " + targetPartner.getPartnerName() + "'s skill once");
        return new PartnerSkillActionResult(
                result.getCoinsAfter(),
                result.getPrestigeAfter(),
                result.getSocialAfter(),
                result.getCheckLog(),
                result.getQuestUpdates(),
                logs
        );
    }

    private PartnerSkillActionResult useCopiedActiveSkill(String copiedEffectId,
                                                          GameSession gameSession,
                                                          GamePlayer gamePlayer,
                                                          Long stateVersion,
                                                          Map<String, Object> payload) {
        return switch (copiedEffectId) {
            case PartnerSkillEffectIds.DJ_BUILDING_CHARM_CHECK_GAIN_COINS ->
                    useDjSkill(gameSession, gamePlayer, stateVersion, payload);
            case PartnerSkillEffectIds.OCTAVIA_BUILDING_MIND_CHECK_GAIN_PRESTIGE ->
                    useOctaviaSkill(gameSession, gamePlayer, stateVersion, payload);
            case PartnerSkillEffectIds.COCO_NEXT_CHECK_CHARM_OR_MIND ->
                    useCocoSkill(gameSession, gamePlayer, payload);
            case PartnerSkillEffectIds.FLURRY_AUTO_ACCEPT_QUEST_IF_EMPTY_ONCE_PER_TURN ->
                    useFlurrySkill(gameSession, gamePlayer);
            case PartnerSkillEffectIds.RAINBOW_SONIC_RAINBOOM_GAP_JUMP ->
                    useRainbowGapJumpSkill(gameSession, gamePlayer, stateVersion, payload);
            case PartnerSkillEffectIds.RARITY_FASHION_DESIGN_DRAW_FASHION ->
                    useRarityFashionSkill(gameSession, gamePlayer, stateVersion, payload);
            case PartnerSkillEffectIds.BOND_RAINBOW_SCOOTALOO_SPEED_TO_SOCIAL ->
                    useRainbowBondSkill(gameSession, gamePlayer, payload);
            default -> throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target partner skill cannot be copied yet");
        };
    }

    private PartnerSkillActionResult useCozyFreeVillainSkill(GameSession gameSession,
                                                             GamePlayer gamePlayer,
                                                             Map<String, Object> payload) {
        if (playerEffectStateMapper.countByTargetAndEffect(
                gameSession.getId(),
                gamePlayer.getId(),
                PartnerSkillEffectIds.COZY_FREE_HELL_RECRUIT_VILLAIN
        ) > 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "Cozy Glow skill already used in this game");
        }
        requireHellCell(gameSession, gamePlayer);
        if (!equivalentPrestigeService.hasAnyGreaterThan(gameSession.getId(), HIGH_EQUIVALENT_PRESTIGE_THRESHOLD)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no player has equivalent prestige greater than 10");
        }
        if (!equivalentPrestigeService.isLowestInGame(gameSession.getId(), gamePlayer.getId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "player is not lowest equivalent prestige");
        }
        PartnerConfig villain = resolveVillainPartner(gameSession.getId(), gamePlayer.getId(), payload);
        PlayerPartner playerPartner = new PlayerPartner();
        playerPartner.setGameId(gameSession.getId());
        playerPartner.setPlayerId(gamePlayer.getId());
        playerPartner.setPartnerId(villain.getId());
        playerPartner.setStatus(PartnerConstants.PARTNER_STATUS_ACTIVE);
        playerPartner.setEffectiveTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        playerPartnerMapper.insert(playerPartner);
        insertPlayerEffect(
                gameSession,
                gamePlayer,
                PartnerSkillEffectIds.COZY_FREE_HELL_RECRUIT_VILLAIN,
                null,
                null
        );
        return new PartnerSkillActionResult(
                safeInt(gamePlayer.getCoins()),
                safeInt(gamePlayer.getPrestige()),
                safeInt(gamePlayer.getCurrentSocialPoints()),
                null,
                List.of(),
                List.of("Cozy Glow pen pal: recruited villain partner " + villain.getPartnerName() + " for free")
        );
    }

    private PartnerSkillActionResult useThoraxReplaceSelfSkill(GameSession gameSession,
                                                               GamePlayer gamePlayer,
                                                               Map<String, Object> payload) {
        if (playerEffectStateMapper.countByTargetAndEffect(
                gameSession.getId(),
                gamePlayer.getId(),
                PartnerSkillEffectIds.THORAX_REPLACE_USED
        ) > 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "Thorax skill already used in this game");
        }
        Long replacementPartnerCardId = resolveOptionalLong(payload, "replacementPartnerCardId");
        if (replacementPartnerCardId == null) {
            List<GamePartnerCard> heldCards = gamePartnerCardMapper.selectTokenHoldCards(
                    gameSession.getId(),
                    gamePlayer.getId()
            );
            if (heldCards.isEmpty()) {
                heldCards = drawThoraxReplacementCards(gameSession, gamePlayer);
            }
            return new PartnerSkillActionResult(
                    safeInt(gamePlayer.getCoins()),
                    safeInt(gamePlayer.getPrestige()),
                    safeInt(gamePlayer.getCurrentSocialPoints()),
                    null,
                    List.of(),
                    thoraxOfferLogs(heldCards)
            );
        }

        GamePartnerCard selectedCard = gamePartnerCardMapper.selectById(replacementPartnerCardId);
        if (selectedCard == null
                || !gameSession.getId().equals(selectedCard.getGameId())
                || !gamePlayer.getId().equals(selectedCard.getOwnerPlayerId())
                || !PartnerConstants.PARTNER_CARD_STATUS_TOKEN_HOLD.equals(selectedCard.getCardStatus())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "replacementPartnerCardId is not a pending Thorax card");
        }
        PartnerConfig replacement = partnerConfigMapper.selectById(selectedCard.getPartnerId());
        if (replacement == null
                || !Integer.valueOf(1).equals(replacement.getEnabled())
                || PartnerConstants.PARTNER_TYPE_VILLAIN.equals(replacement.getPartnerType())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "replacement partner is not available");
        }
        PlayerPartnerDetail thorax = requireActiveOwnedPartner(
                gameSession.getId(),
                gamePlayer.getId(),
                PARTNER_THORAX
        );
        playerPartnerMapper.updateStatus(thorax.getPlayerPartnerId(), PartnerConstants.PARTNER_STATUS_DISMISSED);
        gamePartnerCardMapper.movePlayerCardToDeck(thorax.getPlayerPartnerId());

        PlayerPartner replacementPartner = new PlayerPartner();
        replacementPartner.setGameId(gameSession.getId());
        replacementPartner.setPlayerId(gamePlayer.getId());
        replacementPartner.setPartnerId(replacement.getId());
        replacementPartner.setPartnerCardId(selectedCard.getId());
        replacementPartner.setStatus(PartnerConstants.PARTNER_STATUS_ACTIVE);
        replacementPartner.setEffectiveTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        playerPartnerMapper.insert(replacementPartner);
        gamePartnerCardMapper.moveToPlayer(selectedCard.getId(), gamePlayer.getId(), replacementPartner.getId());

        for (GamePartnerCard heldCard : gamePartnerCardMapper.selectTokenHoldCards(gameSession.getId(), gamePlayer.getId())) {
            if (!heldCard.getId().equals(selectedCard.getId())) {
                gamePartnerCardMapper.moveCardToDeck(heldCard.getId());
            }
        }
        insertPlayerEffect(
                gameSession,
                gamePlayer,
                PartnerSkillEffectIds.THORAX_REPLACE_USED,
                null,
                null
        );
        return new PartnerSkillActionResult(
                safeInt(gamePlayer.getCoins()),
                safeInt(gamePlayer.getPrestige()),
                safeInt(gamePlayer.getCurrentSocialPoints()),
                null,
                List.of(),
                List.of("Thorax changed form: replaced Thorax with " + replacement.getPartnerName())
        );
    }

    private GameCheckResult performSkillCheck(GameSession gameSession,
                                              GamePlayer gamePlayer,
                                              Long stateVersion,
                                              String attributeType,
                                              int difficulty,
                                              Map<String, Object> payload) {
        boolean sweetiePaidRerollIfNeeded = CheckPayloadOptions.sweetiePaidRerollIfNeeded(payload)
                && safeInt(gamePlayer.getCurrentSocialPoints()) >= 1;
        return gameCheckService.performCheck(new GameCheckCommand(
                gameSession.getId(),
                gamePlayer.getId(),
                gamePlayer.getInitialCharacterId(),
                gamePlayer.getCurrentCellId(),
                stateVersion,
                CheckConstants.CHECK_SOURCE_PARTNER_SKILL,
                attributeType,
                difficulty,
                0
        ).withSweetiePaidRerollIfNeeded(sweetiePaidRerollIfNeeded));
    }

    private int resolveCurrentSocial(Long playerId, int fallback) {
        GamePlayer latestPlayer = gamePlayerMapper.selectById(playerId);
        return latestPlayer == null || latestPlayer.getCurrentSocialPoints() == null
                ? fallback
                : latestPlayer.getCurrentSocialPoints();
    }

    private void requireActiveSkill(Long gameId, Long playerId, String partnerCode, String effectId) {
        if (partnerSkillMapper.countActivePlayerPartnerByCode(gameId, playerId, partnerCode) <= 0
                || !hasEffect(gameId, playerId, effectId)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "partner skill is not available");
        }
    }

    private String resolveEffectId(String partnerCode, String skillType, int skillSlot) {
        if (SKILL_TYPE_NORMAL.equals(skillType) && PARTNER_DJ.equals(partnerCode) && skillSlot == 1) {
            return PartnerSkillEffectIds.DJ_BUILDING_CHARM_CHECK_GAIN_COINS;
        }
        if (SKILL_TYPE_NORMAL.equals(skillType) && PARTNER_OCTAVIA.equals(partnerCode) && skillSlot == 1) {
            return PartnerSkillEffectIds.OCTAVIA_BUILDING_MIND_CHECK_GAIN_PRESTIGE;
        }
        if (SKILL_TYPE_NORMAL.equals(skillType) && PARTNER_COCO.equals(partnerCode) && skillSlot == 1) {
            return PartnerSkillEffectIds.COCO_NEXT_CHECK_CHARM_OR_MIND;
        }
        if (SKILL_TYPE_NORMAL.equals(skillType) && PARTNER_FLURRY.equals(partnerCode) && skillSlot == 1) {
            return PartnerSkillEffectIds.FLURRY_AUTO_ACCEPT_QUEST_IF_EMPTY_ONCE_PER_TURN;
        }
        if (SKILL_TYPE_NORMAL.equals(skillType) && PARTNER_RAINBOW.equals(partnerCode) && skillSlot == 1) {
            return PartnerSkillEffectIds.RAINBOW_SONIC_RAINBOOM_GAP_JUMP;
        }
        if (SKILL_TYPE_NORMAL.equals(skillType) && PARTNER_RARITY.equals(partnerCode) && skillSlot == 1) {
            return PartnerSkillEffectIds.RARITY_FASHION_DESIGN_DRAW_FASHION;
        }
        if (SKILL_TYPE_BOND.equals(skillType) && PARTNER_RAINBOW.equals(partnerCode) && skillSlot == 1) {
            return PartnerSkillEffectIds.BOND_RAINBOW_SCOOTALOO_SPEED_TO_SOCIAL;
        }
        throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "partner skill is not implemented");
    }

    private String resolvePartnerCode(Map<String, Object> payload) {
        String partnerCode = resolveText(payload, "partnerCode");
        if (partnerCode == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "partnerCode is required");
        }
        return partnerCode.toUpperCase(Locale.ROOT);
    }

    private int resolveSkillSlot(Map<String, Object> payload) {
        Object rawValue = payload == null ? null : payload.get("skillSlot");
        if (rawValue == null) {
            return 1;
        }
        if (rawValue instanceof Number number) {
            return number.intValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "skillSlot must be a number");
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "skillSlot must be a number");
    }

    private String resolveSkillType(Map<String, Object> payload) {
        String skillType = resolveText(payload, "skillType");
        if (skillType == null) {
            return SKILL_TYPE_NORMAL;
        }
        if (SKILL_TYPE_NORMAL.equals(skillType) || SKILL_TYPE_BOND.equals(skillType)) {
            return skillType;
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "skillType must be NORMAL or BOND");
    }

    private int resolveTransferAmount(Map<String, Object> payload, int maxAmount) {
        Object rawValue = payload == null ? null : payload.get("amount");
        if (rawValue == null) {
            rawValue = payload == null ? null : payload.get("speedPoints");
        }
        if (rawValue == null) {
            return maxAmount;
        }

        int amount;
        if (rawValue instanceof Number number) {
            amount = number.intValue();
        } else if (rawValue instanceof String text && !text.isBlank()) {
            try {
                amount = Integer.parseInt(text.trim());
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "amount must be a positive number");
            }
        } else {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "amount must be a positive number");
        }

        if (amount <= 0 || amount > maxAmount) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "amount must be between 1 and current speed points");
        }
        return amount;
    }

    private String resolveCocoAttribute(Map<String, Object> payload) {
        String attributeType = resolveText(payload, "attributeType");
        if ("CHARM".equals(attributeType) || "MIND".equals(attributeType)) {
            return attributeType;
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "attributeType must be CHARM or MIND");
    }

    private String resolveText(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key) || payload.get(key) == null) {
            return null;
        }
        String value = payload.get(key).toString().trim();
        return value.isEmpty() ? null : value.toUpperCase(Locale.ROOT);
    }

    private void requireSocial(GamePlayer gamePlayer, int cost) {
        if (safeInt(gamePlayer.getCurrentSocialPoints()) < cost) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "not enough social points");
        }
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
        if (rawValue == null) {
            return null;
        }
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Long.valueOf(text.trim());
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, key + " is invalid");
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, key + " is invalid");
    }

    private int resolveTargetSkillSlot(Map<String, Object> payload) {
        Object rawValue = payload == null ? null : payload.get("targetSkillSlot");
        if (rawValue == null) {
            return 1;
        }
        if (rawValue instanceof Number number) {
            return number.intValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "targetSkillSlot must be a number");
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "targetSkillSlot must be a number");
    }

    private PlayerPartnerDetail requireActiveOwnedPartner(Long gameId, Long playerId, String partnerCode) {
        if (partnerCode == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "partnerCode is required");
        }
        for (PlayerPartnerDetail detail : playerPartnerMapper.selectActiveDetailsByGameAndPlayer(gameId, playerId)) {
            if (partnerCode.equals(detail.getPartnerCode())) {
                return detail;
            }
        }
        throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "required partner is not active");
    }

    private void requireHellCell(GameSession gameSession, GamePlayer gamePlayer) {
        MapCell currentCell = mapCellMapper.selectById(gamePlayer.getCurrentCellId());
        if (currentCell == null || !gameSession.getMapConfigId().equals(currentCell.getMapId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "current cell is invalid");
        }
        String name = currentCell.getCellName() == null ? "" : currentCell.getCellName().toUpperCase(Locale.ROOT);
        String tags = currentCell.getInteractionTags() == null ? "" : currentCell.getInteractionTags().toUpperCase(Locale.ROOT);
        if (!name.contains("HELL") && !containsTag(tags, "HELL")) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "current cell is not hell");
        }
    }

    private PartnerConfig resolveVillainPartner(Long gameId, Long playerId, Map<String, Object> payload) {
        Long requestedPartnerId = resolveOptionalLong(payload, "partnerId");
        if (requestedPartnerId != null) {
            PartnerConfig requested = partnerConfigMapper.selectById(requestedPartnerId);
            if (!isAvailableVillain(requested)) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "partner is not an available villain");
            }
            requireVillainNotOwned(gameId, playerId, requested.getId());
            return requested;
        }
        String requestedPartnerCode = resolveText(payload, "partnerCodeToRecruit");
        List<PartnerConfig> villains = partnerConfigMapper.selectEnabledByType(PartnerConstants.PARTNER_TYPE_VILLAIN);
        if (requestedPartnerCode != null) {
            for (PartnerConfig villain : villains) {
                if (requestedPartnerCode.equals(villain.getPartnerCode())) {
                    requireVillainNotOwned(gameId, playerId, villain.getId());
                    return villain;
                }
            }
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "partner is not an available villain");
        }
        for (PartnerConfig villain : villains) {
            if (playerPartnerMapper.selectByGamePlayerAndPartner(gameId, playerId, villain.getId()) == null) {
                return villain;
            }
        }
        throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no villain partner is available");
    }

    private void requireVillainNotOwned(Long gameId, Long playerId, Long partnerId) {
        if (playerPartnerMapper.selectByGamePlayerAndPartner(gameId, playerId, partnerId) != null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "villain partner already recruited");
        }
    }

    private boolean isAvailableVillain(PartnerConfig partnerConfig) {
        return partnerConfig != null
                && Integer.valueOf(1).equals(partnerConfig.getEnabled())
                && PartnerConstants.PARTNER_TYPE_VILLAIN.equals(partnerConfig.getPartnerType());
    }

    private boolean containsTag(String tags, String expectedTag) {
        for (String tag : tags.split(",")) {
            if (expectedTag.equals(tag.trim())) {
                return true;
            }
        }
        return false;
    }

    private List<GamePartnerCard> drawThoraxReplacementCards(GameSession gameSession, GamePlayer gamePlayer) {
        gamePartnerCardMapper.insertDeckCardsForGame(gameSession.getId());
        List<GamePartnerCard> drawnCards = new ArrayList<>(gamePartnerCardMapper.selectDeckCardsRandom(
                gameSession.getId(),
                THORAX_BASE_DRAW_COUNT
        ));
        if (drawnCards.isEmpty()) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "partner deck has no available cards");
        }
        boolean drawBonus = hasEffect(
                gameSession.getId(),
                gamePlayer.getId(),
                PartnerSkillEffectIds.BOND_THORAX_EXTRA_DRAW_STARLIGHT_TRIXIE
        ) && drawnCards.stream().anyMatch(this::isThoraxBonusPartnerCard);
        for (GamePartnerCard drawnCard : drawnCards) {
            gamePartnerCardMapper.moveDeckCardToTokenHold(drawnCard.getId(), gamePlayer.getId());
        }
        drawnCards = new ArrayList<>(gamePartnerCardMapper.selectTokenHoldCards(gameSession.getId(), gamePlayer.getId()));
        if (drawBonus) {
            List<GamePartnerCard> bonusCards = gamePartnerCardMapper.selectDeckCardsRandom(gameSession.getId(), 1);
            if (!bonusCards.isEmpty()) {
                gamePartnerCardMapper.moveDeckCardToTokenHold(bonusCards.get(0).getId(), gamePlayer.getId());
            }
        }
        return gamePartnerCardMapper.selectTokenHoldCards(gameSession.getId(), gamePlayer.getId());
    }

    private boolean isThoraxBonusPartnerCard(GamePartnerCard card) {
        PartnerConfig partnerConfig = partnerConfigMapper.selectById(card.getPartnerId());
        if (partnerConfig == null) {
            return false;
        }
        return PARTNER_STARLIGHT.equals(partnerConfig.getPartnerCode())
                || PARTNER_TRIXIE.equals(partnerConfig.getPartnerCode());
    }

    private List<String> thoraxOfferLogs(List<GamePartnerCard> heldCards) {
        List<String> logs = new ArrayList<>();
        logs.add("Thorax changed form: choose one pending card with replacementPartnerCardId");
        for (GamePartnerCard heldCard : heldCards) {
            PartnerConfig partnerConfig = partnerConfigMapper.selectById(heldCard.getPartnerId());
            String partnerName = partnerConfig == null ? "unknown" : partnerConfig.getPartnerName();
            String partnerCode = partnerConfig == null ? "UNKNOWN" : partnerConfig.getPartnerCode();
            logs.add("Thorax option: partnerCardId=" + heldCard.getId()
                    + ", partnerCode=" + partnerCode
                    + ", name=" + partnerName);
        }
        return logs;
    }

    private int resolveRarityFashionSocialCost(Long gameId, Long playerId) {
        boolean hasCocoBond = hasEffect(gameId, playerId, PartnerSkillEffectIds.BOND_COCO_RARITY_SKILL_SOCIAL_COST_MINUS_1)
                && partnerSkillMapper.countActivePlayerPartnerByCode(gameId, playerId, PARTNER_COCO) > 0;
        return Math.max(0, RARITY_BASE_SOCIAL_COST
                - (hasCocoBond ? RARITY_COCO_BOND_SOCIAL_COST_REDUCTION : 0));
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

    private void insertPlayerEffect(GameSession gameSession,
                                    GamePlayer gamePlayer,
                                    String effectId,
                                    Long expireTurnSeq,
                                    Integer remainingTriggerCount) {
        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(gameSession.getId());
        effectState.setSourcePlayerId(gamePlayer.getId());
        effectState.setTargetPlayerId(gamePlayer.getId());
        effectState.setSpecialEffectId(effectId);
        effectState.setStatus("ACTIVE");
        effectState.setStartRound(gameSession.getCurrentRound());
        effectState.setStartTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setExpireTurnSeq(expireTurnSeq);
        effectState.setRemainingTriggerCount(remainingTriggerCount);
        playerEffectStateMapper.insert(effectState);
    }

    private boolean hasEffect(Long gameId, Long playerId, String effectId) {
        return partnerSkillMapper.countActivePlayerEffect(gameId, playerId, effectId) > 0;
    }

    private boolean hasActiveEffect(Long gameId, Long playerId, String effectId) {
        return !playerEffectStateMapper.selectActiveByTargetAndEffect(gameId, playerId, effectId).isEmpty();
    }

    private long safeTurnSeq(Long turnSeq) {
        return turnSeq == null || turnSeq < 1 ? 1L : turnSeq;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
