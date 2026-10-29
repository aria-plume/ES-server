package com.ariaplume.es.partner.service.impl;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.partner.constant.PartnerConstants;
import com.ariaplume.es.partner.entity.GamePartnerCard;
import com.ariaplume.es.partner.entity.PartnerConfig;
import com.ariaplume.es.partner.entity.PartnerOfferCardDetail;
import com.ariaplume.es.partner.entity.PlayerPartner;
import com.ariaplume.es.partner.entity.PlayerPartnerOffer;
import com.ariaplume.es.partner.mapper.GamePartnerCardMapper;
import com.ariaplume.es.partner.mapper.PartnerConfigMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerOfferMapper;
import com.ariaplume.es.partner.service.PartnerOfferService;
import com.ariaplume.es.partner.service.PartnerRecruitConditionService;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.partner.service.intercept.PartnerRecruitInterceptionService;
import com.ariaplume.es.partner.service.result.PartnerOfferDrawResult;
import com.ariaplume.es.partner.service.result.PartnerOfferRecruitResult;
import com.ariaplume.es.partner.service.result.PartnerRecruitCostResult;
import com.ariaplume.es.partner.service.result.PartnerActionChange;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.partner.vo.PartnerOfferCardVO;
import com.ariaplume.es.partner.vo.PartnerOfferResultVO;
import com.ariaplume.es.rule.check.GameCheckService;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.rule.check.util.CheckPayloadOptions;
import com.ariaplume.es.rule.check.vo.GameCheckResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class PartnerOfferServiceImpl implements PartnerOfferService {

    private static final int PARTNER_OFFER_SOCIAL_COST = 2;
    private static final int DISMISS_SOCIAL_COST = 2;
    private static final String ATTRIBUTE_SOCIAL = "SOCIAL";
    private static final String CHECK_SOURCE_PARTNER_OFFER = "PARTNER_OFFER";

    private final GamePartnerCardMapper gamePartnerCardMapper;
    private final PartnerConfigMapper partnerConfigMapper;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final PlayerPartnerOfferMapper playerPartnerOfferMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final GameCheckService gameCheckService;
    private final PartnerRecruitConditionService partnerRecruitConditionService;
    private final PartnerSkillRuleService partnerSkillRuleService;
    private final List<PartnerRecruitInterceptionService> partnerRecruitInterceptionServices;

    public PartnerOfferServiceImpl(GamePartnerCardMapper gamePartnerCardMapper,
                                   PartnerConfigMapper partnerConfigMapper,
                                   PlayerPartnerMapper playerPartnerMapper,
                                   PlayerPartnerOfferMapper playerPartnerOfferMapper,
                                   GamePlayerMapper gamePlayerMapper,
                                   GameCheckService gameCheckService,
                                   PartnerRecruitConditionService partnerRecruitConditionService,
                                   PartnerSkillRuleService partnerSkillRuleService,
                                   List<PartnerRecruitInterceptionService> partnerRecruitInterceptionServices) {
        this.gamePartnerCardMapper = gamePartnerCardMapper;
        this.partnerConfigMapper = partnerConfigMapper;
        this.playerPartnerMapper = playerPartnerMapper;
        this.playerPartnerOfferMapper = playerPartnerOfferMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.gameCheckService = gameCheckService;
        this.partnerRecruitConditionService = partnerRecruitConditionService;
        this.partnerSkillRuleService = partnerSkillRuleService;
        this.partnerRecruitInterceptionServices = partnerRecruitInterceptionServices == null
                ? List.of()
                : partnerRecruitInterceptionServices;
    }

    @Override
    @Transactional
    public PartnerOfferDrawResult drawOffer(GameSession gameSession,
                                            GamePlayer gamePlayer,
                                            Long stateVersion,
                                            Map<String, Object> payload) {
        int currentSocial = gamePlayer.getCurrentSocialPoints() == null ? 0 : gamePlayer.getCurrentSocialPoints();
        if (currentSocial < PARTNER_OFFER_SOCIAL_COST) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH);
        }

        List<PartnerActionChange> changes = returnOpenOfferCards(gameSession.getId(), gamePlayer.getId());
        gamePartnerCardMapper.insertDeckCardsForGame(gameSession.getId());

        int socialAfter = currentSocial - PARTNER_OFFER_SOCIAL_COST;
        requireWrite(gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), socialAfter));
        changes.add(PartnerActionChange.resource(gamePlayer.getId(), "SOCIAL", -PARTNER_OFFER_SOCIAL_COST, "PARTNER_OFFER_DRAW"));

        boolean sweetiePaidRerollIfNeeded = CheckPayloadOptions.sweetiePaidRerollIfNeeded(payload)
                && socialAfter >= 1;
        GameCheckResult checkResult = gameCheckService.performCheck(new GameCheckCommand(
                gameSession.getId(),
                gamePlayer.getId(),
                gamePlayer.getInitialCharacterId(),
                gamePlayer.getCurrentCellId(),
                stateVersion,
                CHECK_SOURCE_PARTNER_OFFER,
                ATTRIBUTE_SOCIAL,
                0,
                0
        ).withSweetiePaidRerollIfNeeded(sweetiePaidRerollIfNeeded));
        CheckLogVO checkLog = checkResult.getCheckLog();
        int extraSocialChange = resolveCurrentSocial(gamePlayer.getId(), socialAfter) - socialAfter;
        if (extraSocialChange != 0) changes.add(PartnerActionChange.resource(
                gamePlayer.getId(), "SOCIAL", extraSocialChange, "PARTNER_OFFER_CHECK"));
        changes.add(PartnerActionChange.check(gamePlayer.getId(), checkLog, CHECK_SOURCE_PARTNER_OFFER));
        int finalValue = checkLog.getFinalValue() == null ? 0 : checkLog.getFinalValue();
        int desiredCardCount = resolveOfferCardCount(finalValue)
                + partnerSkillRuleService.resolvePartnerOfferExtraCards(gameSession.getId(), gamePlayer.getId());

        List<GamePartnerCard> deckCards = gamePartnerCardMapper.selectDeckCardsRandom(
                gameSession.getId(),
                desiredCardCount
        );
        List<GamePartnerCard> tokenHoldCards = gamePartnerCardMapper.selectTokenHoldCards(
                gameSession.getId(),
                gamePlayer.getId()
        );
        if (deckCards.isEmpty() && tokenHoldCards.isEmpty()) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "partner deck has no available cards");
        }

        PlayerPartnerOffer offer = new PlayerPartnerOffer();
        offer.setGameId(gameSession.getId());
        offer.setPlayerId(gamePlayer.getId());
        offer.setStatus(PartnerConstants.PARTNER_OFFER_STATUS_OPEN);
        offer.setCheckResult(finalValue);
        offer.setOfferedCount(deckCards.size() + tokenHoldCards.size());
        offer.setCreatedRound(gameSession.getCurrentRound());
        offer.setCreatedTurnSeq(gameSession.getCurrentTurnSeq());
        requireWrite(playerPartnerOfferMapper.insert(offer));
        if (offer.getId() == null) throw new IllegalStateException("候选抽取未生成候选实例");
        changes.replaceAll(change -> change.offerId() == null
                ? change.withIdentity(null, null, null, null, offer.getId(), null) : change);

        int slotNo = 1;
        for (GamePartnerCard deckCard : deckCards) {
            requireWrite(gamePartnerCardMapper.moveToOffer(deckCard.getId(), offer.getId(), slotNo));
            changes.add(cardChange(GameEventTypes.PARTNER_OFFER_REVEALED, gamePlayer.getId(), deckCard,
                    offer.getId(), "DECK", "OFFER", "PARTNER_OFFER_DRAW"));
            slotNo++;
        }
        for (GamePartnerCard tokenHoldCard : tokenHoldCards) {
            requireWrite(gamePartnerCardMapper.moveHeldCardToOffer(tokenHoldCard.getId(), offer.getId(), slotNo));
            changes.add(cardChange(GameEventTypes.PARTNER_OFFER_REVEALED, gamePlayer.getId(), tokenHoldCard,
                    offer.getId(), "TOKEN_HOLD", "OFFER", "PARTNER_OFFER_DRAW"));
            slotNo++;
        }

        List<PartnerOfferCardVO> offeredCards = buildOfferCards(offer.getId());
        PartnerOfferResultVO partnerOffer = new PartnerOfferResultVO(
                offer.getId(),
                PARTNER_OFFER_SOCIAL_COST,
                resolveCurrentSocial(gamePlayer.getId(), socialAfter),
                finalValue,
                offeredCards.size(),
                checkLog,
                offeredCards
        );
        String message = "player " + gamePlayer.getId() + " revealed "
                + offeredCards.size() + " partner cards";
        return new PartnerOfferDrawResult(partnerOffer, message).withChanges(changes);
    }

    @Override
    @Transactional
    public PartnerOfferRecruitResult recruitFromOffer(GameSession gameSession,
                                                      GamePlayer gamePlayer,
                                                      Long offerId,
                                                      Long partnerCardId,
                                                      Long dismissPlayerPartnerId,
                                                      Long stateVersion,
                                                      Map<String, Object> payload) {
        GamePartnerCard selectedCard = gamePartnerCardMapper.selectOfferCardForPlayer(
                gameSession.getId(),
                gamePlayer.getId(),
                offerId,
                partnerCardId
        );
        if (selectedCard == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "invalid partner offer card");
        }

        PartnerConfig partnerConfig = partnerConfigMapper.selectById(selectedCard.getPartnerId());
        if (partnerConfig == null || partnerConfig.getEnabled() == null || partnerConfig.getEnabled() != 1) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "invalid partner");
        }

        List<PartnerActionChange> changes = new ArrayList<>();
        var originalOfferCards = gamePartnerCardMapper.selectByOfferId(offerId);
        for (PartnerRecruitInterceptionService interceptionService : partnerRecruitInterceptionServices) {
            PartnerOfferRecruitResult interceptedResult = interceptionService.interceptRecruitFromOffer(
                    gameSession,
                    gamePlayer,
                    offerId,
                    selectedCard,
                    partnerConfig,
                    stateVersion,
                    payload
            );
            if (interceptedResult != null) {
                for (var change : interceptedResult.getChanges()) changes.add(change.withIdentity(
                        null, partnerConfig.getId(), partnerConfig.getPartnerCode(), partnerConfig.getPartnerName(), offerId, selectedCard.getId()));
                for (var card : originalOfferCards) {
                    var after = gamePartnerCardMapper.selectById(card.getId());
                    if ("OFFER".equals(card.getCardStatus()) && after != null && "DECK".equals(after.getCardStatus())) {
                        changes.add(cardChange(GameEventTypes.PARTNER_OFFER_RETURNED, gamePlayer.getId(), card,
                                offerId, "OFFER", "DECK", "RECRUIT_INTERCEPTED"));
                    }
                }
                return interceptedResult.withChanges(changes, interceptedResult.getItemChanges());
            }
        }

        int coinsAfterDismiss = gamePlayer.getCoins() == null ? 0 : gamePlayer.getCoins();
        int prestigeAfterDismiss = gamePlayer.getPrestige() == null ? 0 : gamePlayer.getPrestige();
        int currentSocial = gamePlayer.getCurrentSocialPoints() == null ? 0 : gamePlayer.getCurrentSocialPoints();
        Long dismissedId = null;
        PlayerPartner dismissedPartner = null;
        int dismissSocialCost = DISMISS_SOCIAL_COST;
        if (partnerSkillRuleService.wouldExceedPartnerSlotLimit(
                gameSession.getId(),
                gamePlayer.getId(),
                partnerConfig.getId()
        )) {
            dismissSocialCost = partnerSkillRuleService.resolvePartnerDismissSocialCost(
                    gameSession.getId(),
                    gamePlayer.getId(),
                    DISMISS_SOCIAL_COST
            );
            if (dismissPlayerPartnerId == null) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "dismissPlayerPartnerId is required");
            }
            if (currentSocial < dismissSocialCost) {
                changes.addAll(returnOfferCards(offerId, gamePlayer.getId(), null, "PARTNER_LIMIT_REJECTED"));
                requireWrite(playerPartnerOfferMapper.updateStatus(offerId, PartnerConstants.PARTNER_OFFER_STATUS_RETURNED));
                String message = "player " + gamePlayer.getId() + " could not recruit partner "
                        + partnerConfig.getPartnerName() + " because partner slots are full";
                return new PartnerOfferRecruitResult(
                        partnerConfig,
                        null,
                        coinsAfterDismiss,
                        prestigeAfterDismiss,
                        currentSocial,
                        null,
                        null,
                        message
                ).withChanges(changes, List.of());
            }

            dismissedPartner = playerPartnerMapper.selectOwnedById(
                    gameSession.getId(),
                    gamePlayer.getId(),
                    dismissPlayerPartnerId
            );
            if (dismissedPartner == null) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid dismissPlayerPartnerId");
            }
        }

        PartnerRecruitCostResult costResult = partnerRecruitConditionService.payRecruitCost(
                gameSession,
                gamePlayer,
                partnerConfig,
                stateVersion,
                payload
        );
        for (var change : costResult.getChanges()) changes.add(change.withIdentity(
                null, partnerConfig.getId(), partnerConfig.getPartnerCode(), partnerConfig.getPartnerName(), offerId, selectedCard.getId()));
        if (!costResult.isPassed()) {
            String message = "player " + gamePlayer.getId() + " could not recruit partner "
                    + partnerConfig.getPartnerName() + ": " + costResult.getMessage();
            return new PartnerOfferRecruitResult(
                    partnerConfig,
                    null,
                    costResult.getCoinsAfter(),
                    costResult.getPrestigeAfter(),
                    costResult.getSocialAfter(),
                    costResult.getPaymentDescription(),
                    null,
                    message
            ).withChanges(changes, costResult.getItemChanges());
        }

        int socialAfter = costResult.getSocialAfter() == null ? 0 : costResult.getSocialAfter();
        int prestigeAfter = costResult.getPrestigeAfter() == null ? 0 : costResult.getPrestigeAfter();
        if (dismissedPartner != null) {
            if (socialAfter < dismissSocialCost) {
                changes.addAll(returnOfferCards(offerId, gamePlayer.getId(), null, "DISMISS_COST_REJECTED"));
                requireWrite(playerPartnerOfferMapper.updateStatus(offerId, PartnerConstants.PARTNER_OFFER_STATUS_RETURNED));
                String message = "player " + gamePlayer.getId() + " could not recruit partner "
                        + partnerConfig.getPartnerName() + " because dismiss cost is no longer affordable";
                return new PartnerOfferRecruitResult(
                        partnerConfig,
                        null,
                        costResult.getCoinsAfter(),
                        costResult.getPrestigeAfter(),
                        socialAfter,
                        costResult.getPaymentDescription(),
                        null,
                        message
                ).withChanges(changes, costResult.getItemChanges());
            }
            requireWrite(playerPartnerMapper.updateStatus(dismissedPartner.getId(), PartnerConstants.PARTNER_STATUS_DISMISSED));
            int returned = gamePartnerCardMapper.movePlayerCardToDeck(dismissedPartner.getId());
            if (dismissedPartner.getPartnerCardId() != null) requireWrite(returned);
            PartnerConfig dismissedConfig = partnerConfigMapper.selectById(dismissedPartner.getPartnerId());
            changes.add(new PartnerActionChange(GameEventTypes.PARTNER_DISMISSED, gamePlayer.getId(),
                    dismissedPartner.getId(), dismissedPartner.getPartnerId(),
                    dismissedConfig == null ? null : dismissedConfig.getPartnerCode(),
                    dismissedConfig == null ? null : dismissedConfig.getPartnerName(), offerId,
                    dismissedPartner.getPartnerCardId(), dismissedPartner.getStatus(), "DISMISSED", null, -1, "PARTNER_REPLACEMENT"));
            socialAfter -= dismissSocialCost;
            int refund = partnerSkillRuleService.resolvePartnerDismissPrestigeRefund(
                    gameSession.getId(),
                    gamePlayer.getId()
            );
            prestigeAfter += refund;
            if (dismissSocialCost != 0) changes.add(PartnerActionChange.resource(gamePlayer.getId(), "SOCIAL", -dismissSocialCost, "PARTNER_DISMISS_COST"));
            if (refund != 0) changes.add(PartnerActionChange.resource(gamePlayer.getId(), "PRESTIGE", refund, "PARTNER_DISMISS_REFUND"));
            requireWrite(gamePlayerMapper.updateCoinsPrestigeAndSocialPoints(
                    gamePlayer.getId(),
                    costResult.getCoinsAfter(),
                    prestigeAfter,
                    socialAfter
            ));
            dismissedId = dismissedPartner.getId();
        }

        PlayerPartner playerPartner = new PlayerPartner();
        playerPartner.setGameId(gameSession.getId());
        playerPartner.setPlayerId(gamePlayer.getId());
        playerPartner.setPartnerId(partnerConfig.getId());
        playerPartner.setPartnerCardId(selectedCard.getId());
        playerPartner.setStatus(PartnerConstants.PARTNER_STATUS_PENDING_ACTIVE);
        playerPartner.setEffectiveTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()) + 1);
        requireWrite(playerPartnerMapper.insert(playerPartner));
        if (playerPartner.getId() == null) throw new IllegalStateException("候选招募未生成伙伴实例");

        requireWrite(gamePartnerCardMapper.moveToPlayer(selectedCard.getId(), gamePlayer.getId(), playerPartner.getId()));
        changes.add(new PartnerActionChange(GameEventTypes.PARTNER_RECRUITED, gamePlayer.getId(), playerPartner.getId(),
                partnerConfig.getId(), partnerConfig.getPartnerCode(), partnerConfig.getPartnerName(), offerId,
                selectedCard.getId(), "OFFER", playerPartner.getStatus(), null, 1, "PARTNER_OFFER_RECRUIT"));
        changes.addAll(returnOfferCards(offerId, gamePlayer.getId(), selectedCard.getId(), "UNCHOSEN_PARTNER"));
        requireWrite(playerPartnerOfferMapper.updateStatus(offerId, PartnerConstants.PARTNER_OFFER_STATUS_RECRUITED));

        String message = "player " + gamePlayer.getId() + " recruited partner "
                + partnerConfig.getPartnerName() + ", effective next turn";
        return new PartnerOfferRecruitResult(
                partnerConfig,
                playerPartner,
                costResult.getCoinsAfter(),
                prestigeAfter,
                socialAfter,
                costResult.getPaymentDescription(),
                dismissedId,
                message
        ).withChanges(changes, costResult.getItemChanges());
    }

    private List<PartnerActionChange> returnOpenOfferCards(Long gameId, Long playerId) {
        PlayerPartnerOffer openOffer = playerPartnerOfferMapper.selectOpenByGameAndPlayer(gameId, playerId);
        if (openOffer == null) {
            return new ArrayList<>();
        }
        var changes = returnOfferCards(openOffer.getId(), playerId, null, "OLD_PARTNER_OFFER");
        requireWrite(playerPartnerOfferMapper.updateStatus(openOffer.getId(), PartnerConstants.PARTNER_OFFER_STATUS_RETURNED));
        return changes;
    }

    private List<PartnerActionChange> returnOfferCards(Long offerId, Long playerId, Long excludedId, String source) {
        var cards = gamePartnerCardMapper.selectByOfferId(offerId).stream()
                .filter(card -> "OFFER".equals(card.getCardStatus()) && !card.getId().equals(excludedId)).toList();
        int changed = excludedId == null ? gamePartnerCardMapper.moveOfferCardsToDeck(offerId)
                : gamePartnerCardMapper.moveOfferCardsToDeckExcept(offerId, excludedId);
        if (changed != cards.size()) throw new IllegalStateException("候选回收数量与实际卡牌不一致");
        List<PartnerActionChange> changes = new ArrayList<>();
        for (var card : cards) changes.add(cardChange(GameEventTypes.PARTNER_OFFER_RETURNED, playerId, card,
                offerId, "OFFER", "DECK", source));
        return changes;
    }

    private PartnerActionChange cardChange(String type, Long playerId, GamePartnerCard card, Long offerId,
                                            String from, String to, String source) {
        PartnerConfig config = partnerConfigMapper.selectById(card.getPartnerId());
        return new PartnerActionChange(type, playerId, card.getPlayerPartnerId(), card.getPartnerId(),
                config == null ? null : config.getPartnerCode(), config == null ? null : config.getPartnerName(),
                offerId, card.getId(), from, to, null, null, source);
    }

    private void requireWrite(int count) {
        if (count != 1) throw new IllegalStateException("伙伴招募状态写入失败");
    }

    private int resolveOfferCardCount(int finalValue) {
        if (finalValue <= 4) {
            return 1;
        }
        if (finalValue <= 6) {
            return 2;
        }
        if (finalValue <= 8) {
            return 3;
        }
        return 4;
    }

    private Long safeTurnSeq(Long currentTurnSeq) {
        return currentTurnSeq == null || currentTurnSeq < 1 ? 1L : currentTurnSeq;
    }

    private int resolveCurrentSocial(Long playerId, int fallback) {
        GamePlayer latestPlayer = gamePlayerMapper.selectById(playerId);
        return latestPlayer == null || latestPlayer.getCurrentSocialPoints() == null
                ? fallback
                : latestPlayer.getCurrentSocialPoints();
    }

    private List<PartnerOfferCardVO> buildOfferCards(Long offerId) {
        List<PartnerOfferCardDetail> details = gamePartnerCardMapper.selectOfferDetails(offerId);
        List<PartnerOfferCardVO> cards = new ArrayList<>();
        for (PartnerOfferCardDetail detail : details) {
            cards.add(new PartnerOfferCardVO(
                    detail.getPartnerCardId(),
                    detail.getOfferSlotNo(),
                    detail.getPartnerId(),
                    detail.getPartnerCode(),
                    detail.getPartnerName(),
                    detail.getPartnerType(),
                    detail.getDescription(),
                    detail.getAttrStrength(),
                    detail.getAttrSpeed(),
                    detail.getAttrMagic(),
                    detail.getAttrCharm(),
                    detail.getAttrMind(),
                    detail.getAttrSocial(),
                    detail.getRecruitCondition(),
                    detail.getSkillOne(),
                    detail.getSkillTwo(),
                    detail.getBondSkill()
            ));
        }
        return cards;
    }
}
