package com.ariaplume.es.game.action.impl;

import com.ariaplume.es.boss.action.BossAvailableActionProvider;
import com.ariaplume.es.boss.mapper.GameBossPendingEffectMapper;
import com.ariaplume.es.character.action.CharacterSkillAvailableActionProvider;
import com.ariaplume.es.game.action.AvailableActionContext;
import com.ariaplume.es.game.action.AvailableActionProvider;
import com.ariaplume.es.game.action.AvailableActionService;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.vo.AvailableActionVO;
import com.ariaplume.es.investigation.action.InvestigationAvailableActionProvider;
import com.ariaplume.es.item.action.ItemAvailableActionProvider;
import com.ariaplume.es.item.turnstart.TurnStartEffectService;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.partner.entity.PlayerPartnerOffer;
import com.ariaplume.es.partner.mapper.PlayerPartnerOfferMapper;
import com.ariaplume.es.partner.service.PartnerActiveSkillService;
import com.ariaplume.es.quest.action.QuestAvailableActionProvider;
import com.ariaplume.es.railway.action.RailwayAvailableActionProvider;
import com.ariaplume.es.shop.action.ShopAvailableActionProvider;
import com.ariaplume.es.steal.action.StealAvailableActionProvider;
import com.ariaplume.es.work.entity.WorkConfig;
import com.ariaplume.es.work.mapper.WorkConfigMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class AvailableActionServiceImpl implements AvailableActionService {

    private final MapCellMapper mapCellMapper;
    private final WorkConfigMapper workConfigMapper;
    private final ShopAvailableActionProvider shopAvailableActionProvider;
    private final ItemAvailableActionProvider itemAvailableActionProvider;
    private final QuestAvailableActionProvider questAvailableActionProvider;
    private final InvestigationAvailableActionProvider investigationAvailableActionProvider;
    private final BossAvailableActionProvider bossAvailableActionProvider;
    private final GameBossPendingEffectMapper gameBossPendingEffectMapper;
    private final StealAvailableActionProvider stealAvailableActionProvider;
    private final TurnStartEffectService turnStartEffectService;
    private final PlayerPartnerOfferMapper playerPartnerOfferMapper;
    private final PartnerActiveSkillService partnerActiveSkillService;
    private final CharacterSkillAvailableActionProvider characterSkillAvailableActionProvider;
    private final RailwayAvailableActionProvider railwayAvailableActionProvider;

    public AvailableActionServiceImpl(MapCellMapper mapCellMapper,
                                      WorkConfigMapper workConfigMapper,
                                      ShopAvailableActionProvider shopAvailableActionProvider,
                                      ItemAvailableActionProvider itemAvailableActionProvider,
                                      QuestAvailableActionProvider questAvailableActionProvider,
                                      InvestigationAvailableActionProvider investigationAvailableActionProvider,
                                      BossAvailableActionProvider bossAvailableActionProvider,
                                      GameBossPendingEffectMapper gameBossPendingEffectMapper,
                                      StealAvailableActionProvider stealAvailableActionProvider,
                                      TurnStartEffectService turnStartEffectService,
                                      PlayerPartnerOfferMapper playerPartnerOfferMapper,
                                      PartnerActiveSkillService partnerActiveSkillService,
                                      CharacterSkillAvailableActionProvider characterSkillAvailableActionProvider,
                                      RailwayAvailableActionProvider railwayAvailableActionProvider) {
        this.mapCellMapper = mapCellMapper;
        this.workConfigMapper = workConfigMapper;
        this.shopAvailableActionProvider = shopAvailableActionProvider;
        this.itemAvailableActionProvider = itemAvailableActionProvider;
        this.questAvailableActionProvider = questAvailableActionProvider;
        this.investigationAvailableActionProvider = investigationAvailableActionProvider;
        this.bossAvailableActionProvider = bossAvailableActionProvider;
        this.gameBossPendingEffectMapper = gameBossPendingEffectMapper;
        this.stealAvailableActionProvider = stealAvailableActionProvider;
        this.turnStartEffectService = turnStartEffectService;
        this.playerPartnerOfferMapper = playerPartnerOfferMapper;
        this.partnerActiveSkillService = partnerActiveSkillService;
        this.characterSkillAvailableActionProvider = characterSkillAvailableActionProvider;
        this.railwayAvailableActionProvider = railwayAvailableActionProvider;
    }

    @Override
    public List<AvailableActionVO> getAvailableActions(GameSession gameSession,
                                                       GamePlayer gamePlayer,
                                                       Long currentUserId) {
        if (GameConstants.GAME_STATUS_FINISHED.equals(gameSession.getStatus())) {
            return buildFinishedAvailableActions();
        }

        boolean isRunning = GameConstants.GAME_STATUS_RUNNING.equals(gameSession.getStatus());
        boolean isCurrentPlayer = currentUserId.equals(gameSession.getCurrentTurnUserId());
        if (isRunning && isCurrentPlayer && hasPendingBossEffect(gameSession, gamePlayer)) {
            return buildPendingBossEffectActions();
        }
        if (isRunning && isCurrentPlayer && turnStartEffectService.hasPendingEffects(gameSession, gamePlayer)) {
            return buildPendingTurnStartActions();
        }
        boolean hasSpeed = gamePlayer.getCurrentSpeedPoints() != null
                && gamePlayer.getCurrentSpeedPoints() > 0;
        WorkConfig workConfig = workConfigMapper.selectByCellId(gamePlayer.getCurrentCellId());
        boolean hasWork = workConfig != null;
        boolean hasSocialForWork = hasWork
                && gamePlayer.getCurrentSocialPoints() != null
                && gamePlayer.getCurrentSocialPoints() >= workConfig.getSocialCost();
        MapCell currentCell = mapCellMapper.selectById(gamePlayer.getCurrentCellId());

        AvailableActionContext context = new AvailableActionContext(
                gameSession,
                gamePlayer,
                currentUserId,
                currentCell,
                isRunning,
                isCurrentPlayer
        );

        List<AvailableActionVO> actions = new ArrayList<>();
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_MOVE_ONE_STEP,
                isRunning && isCurrentPlayer && hasSpeed,
                resolveMoveUnavailableReason(isRunning, isCurrentPlayer, hasSpeed)
        ));
        addProviderActions(actions, railwayAvailableActionProvider, context);
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_WORK,
                isRunning && isCurrentPlayer && hasWork && hasSocialForWork,
                resolveWorkUnavailableReason(isRunning, isCurrentPlayer, hasWork, hasSocialForWork)
        ));
        addProviderActions(actions, shopAvailableActionProvider, context);
        addProviderActions(actions, itemAvailableActionProvider, context);
        addProviderActions(actions, stealAvailableActionProvider, context);
        boolean hasPartnerActiveSkill = hasAvailablePartnerSkill(gameSession, gamePlayer);
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_USE_PARTNER_SKILL,
                isRunning && isCurrentPlayer && hasPartnerActiveSkill,
                resolvePartnerSkillUnavailableReason(isRunning, isCurrentPlayer, hasPartnerActiveSkill)
        ));
        addProviderActions(actions, characterSkillAvailableActionProvider, context);
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_RECRUIT_PARTNER,
                isRunning && isCurrentPlayer,
                resolveCurrentTurnUnavailableReason(isRunning, isCurrentPlayer)
        ));
        boolean atPartnerSummon = hasInteractionTag(currentCell, "PARTNER_SUMMON");
        boolean hasSocialForPartnerOffer = gamePlayer.getCurrentSocialPoints() != null
                && gamePlayer.getCurrentSocialPoints() >= 2;
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_DRAW_PARTNER_OFFER,
                isRunning && isCurrentPlayer && atPartnerSummon && hasSocialForPartnerOffer,
                resolvePartnerOfferUnavailableReason(
                        isRunning,
                        isCurrentPlayer,
                        atPartnerSummon,
                        hasSocialForPartnerOffer
                )
        ));
        PlayerPartnerOffer openPartnerOffer = playerPartnerOfferMapper.selectOpenByGameAndPlayer(
                gameSession.getId(),
                gamePlayer.getId()
        );
        boolean hasOpenPartnerOffer = openPartnerOffer != null;
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_RECRUIT_PARTNER_FROM_OFFER,
                isRunning && isCurrentPlayer && atPartnerSummon && hasOpenPartnerOffer,
                resolvePartnerOfferRecruitUnavailableReason(
                        isRunning,
                        isCurrentPlayer,
                        atPartnerSummon,
                        hasOpenPartnerOffer
                )
        ));
        addProviderActions(actions, questAvailableActionProvider, context);
        boolean atExchange = hasInteractionTag(currentCell, "EXCHANGE");
        boolean hasSocialForResourceExchange = gamePlayer.getCurrentSocialPoints() != null
                && gamePlayer.getCurrentSocialPoints() >= 2;
        boolean hasResourceForExchange = (gamePlayer.getCoins() != null && gamePlayer.getCoins() >= 2)
                || (gamePlayer.getPrestige() != null && gamePlayer.getPrestige() >= 1);
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_RESOURCE_EXCHANGE,
                isRunning && isCurrentPlayer && atExchange && hasSocialForResourceExchange && hasResourceForExchange,
                resolveResourceExchangeUnavailableReason(
                        isRunning,
                        isCurrentPlayer,
                        atExchange,
                        hasSocialForResourceExchange,
                        hasResourceForExchange
                )
        ));
        addProviderActions(actions, investigationAvailableActionProvider, context);
        addProviderActions(actions, bossAvailableActionProvider, context);
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_END_TURN,
                isRunning && isCurrentPlayer,
                resolveCurrentTurnUnavailableReason(isRunning, isCurrentPlayer)
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_RESOLVE_TURN_START_EFFECT,
                false,
                "no pending turn start effect"
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_RESOLVE_BOSS_PENDING_EFFECT,
                false,
                "no pending boss effect"
        ));

        return actions;
    }

    private void addProviderActions(List<AvailableActionVO> actions,
                                    AvailableActionProvider provider,
                                    AvailableActionContext context) {
        try {
            List<AvailableActionVO> providerActions = provider.getAvailableActions(context);
            if (providerActions != null) {
                actions.addAll(providerActions);
            }
        } catch (Exception e) {
            // 可用行动列表是前端入口，单个业务模块异常不能拖垮整个对局。
            e.printStackTrace();
        }
    }

    private boolean hasAvailablePartnerSkill(GameSession gameSession, GamePlayer gamePlayer) {
        try {
            return partnerActiveSkillService.hasAvailableActiveSkill(
                    gameSession.getId(),
                    gamePlayer.getId()
            );
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private List<AvailableActionVO> buildPendingBossEffectActions() {
        List<AvailableActionVO> actions = buildLockedActions("pending boss effect");
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_RESOLVE_BOSS_PENDING_EFFECT, true, null));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_RESOLVE_TURN_START_EFFECT, false, "pending boss effect"));
        return actions;
    }

    private List<AvailableActionVO> buildPendingTurnStartActions() {
        String reason = "pending turn start effect";
        List<AvailableActionVO> actions = buildLockedActions(reason);
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_RESOLVE_TURN_START_EFFECT, true, null));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_RESOLVE_BOSS_PENDING_EFFECT, false, reason));

        return actions;
    }

    private List<AvailableActionVO> buildLockedActions(String reason) {
        List<AvailableActionVO> actions = new ArrayList<>();
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_MOVE_ONE_STEP, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_USE_RAILWAY, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_WORK, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_SHOP_BUY_ITEM, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_SHOP_SELL_ITEM, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_SHOP_REFRESH, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_PLAY_ITEM, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_EQUIP_ITEM, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_USE_ITEM, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_UNEQUIP_ITEM, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_DISCARD_ITEM, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_STEAL, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_USE_PARTNER_SKILL, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_USE_CHARACTER_SKILL, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_DRAW_PARTNER_OFFER, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_RECRUIT_PARTNER_FROM_OFFER, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_RECRUIT_PARTNER, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_ACCEPT_QUEST, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_REFRESH_QUEST_OFFERS, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_QUEST_FULL_SOCIAL_CHECK, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_QUEST_SOCIAL_CHECK, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_RESOURCE_EXCHANGE, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_INVESTIGATE, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_RESOLVE_INVESTIGATION_CARD, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_SUBMIT_BOSS_PROGRESS, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_USE_BOSS_SKILL, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_CLAIM_SOMBRA_CRYSTAL_HEART, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_END_TURN, false, reason));
        return actions;
    }

    private List<AvailableActionVO> buildFinishedAvailableActions() {
        List<AvailableActionVO> actions = new ArrayList<>();
        String reason = "game is finished";

        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_MOVE_ONE_STEP, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_USE_RAILWAY, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_WORK, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_SHOP_BUY_ITEM, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_SHOP_SELL_ITEM, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_SHOP_REFRESH, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_PLAY_ITEM, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_EQUIP_ITEM, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_USE_ITEM, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_UNEQUIP_ITEM, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_DISCARD_ITEM, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_STEAL, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_USE_PARTNER_SKILL, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_USE_CHARACTER_SKILL, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_DRAW_PARTNER_OFFER, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_RECRUIT_PARTNER_FROM_OFFER, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_RECRUIT_PARTNER, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_ACCEPT_QUEST, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_REFRESH_QUEST_OFFERS, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_QUEST_FULL_SOCIAL_CHECK, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_QUEST_SOCIAL_CHECK, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_RESOURCE_EXCHANGE, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_INVESTIGATE, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_RESOLVE_INVESTIGATION_CARD, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_SUBMIT_BOSS_PROGRESS, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_USE_BOSS_SKILL, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_CLAIM_SOMBRA_CRYSTAL_HEART, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_RESOLVE_TURN_START_EFFECT, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_RESOLVE_BOSS_PENDING_EFFECT, false, reason));
        actions.add(new AvailableActionVO(GameConstants.ACTION_TYPE_END_TURN, false, reason));

        return actions;
    }

    private String resolveMoveUnavailableReason(boolean isRunning, boolean isCurrentPlayer, boolean hasSpeed) {
        if (!isRunning) {
            return "game is not running";
        }
        if (!isCurrentPlayer) {
            return "not current turn";
        }
        if (!hasSpeed) {
            return "not enough speed points";
        }
        return null;
    }

    private String resolveCurrentTurnUnavailableReason(boolean isRunning, boolean isCurrentPlayer) {
        if (!isRunning) {
            return "game is not running";
        }
        if (!isCurrentPlayer) {
            return "not current turn";
        }
        return null;
    }

    private String resolveWorkUnavailableReason(boolean isRunning,
                                                boolean isCurrentPlayer,
                                                boolean hasWork,
                                                boolean hasSocialForWork) {
        String reason = resolveCurrentTurnUnavailableReason(isRunning, isCurrentPlayer);
        if (reason != null) {
            return reason;
        }
        if (!hasWork) {
            return "current cell is not a work cell";
        }
        if (!hasSocialForWork) {
            return "not enough social points";
        }
        return null;
    }

    private String resolvePartnerOfferUnavailableReason(boolean isRunning,
                                                        boolean isCurrentPlayer,
                                                        boolean atPartnerSummon,
                                                        boolean hasSocialForPartnerOffer) {
        String reason = resolveCurrentTurnUnavailableReason(isRunning, isCurrentPlayer);
        if (reason != null) {
            return reason;
        }
        if (!atPartnerSummon) {
            return "current cell is not a partner summon cell";
        }
        if (!hasSocialForPartnerOffer) {
            return "not enough social points";
        }
        return null;
    }

    private String resolvePartnerSkillUnavailableReason(boolean isRunning,
                                                        boolean isCurrentPlayer,
                                                        boolean hasPartnerActiveSkill) {
        String reason = resolveCurrentTurnUnavailableReason(isRunning, isCurrentPlayer);
        if (reason != null) {
            return reason;
        }
        if (!hasPartnerActiveSkill) {
            return "no available partner active skill";
        }
        return null;
    }

    private String resolveResourceExchangeUnavailableReason(boolean isRunning,
                                                           boolean isCurrentPlayer,
                                                           boolean atExchange,
                                                           boolean hasSocialForResourceExchange,
                                                           boolean hasResourceForExchange) {
        String reason = resolveCurrentTurnUnavailableReason(isRunning, isCurrentPlayer);
        if (reason != null) {
            return reason;
        }
        if (!atExchange) {
            return "current cell is not an exchange cell";
        }
        if (!hasSocialForResourceExchange) {
            return "not enough social points";
        }
        if (!hasResourceForExchange) {
            return "not enough exchange resources";
        }
        return null;
    }

    private String resolvePartnerOfferRecruitUnavailableReason(boolean isRunning,
                                                               boolean isCurrentPlayer,
                                                               boolean atPartnerSummon,
                                                               boolean hasOpenPartnerOffer) {
        String reason = resolveCurrentTurnUnavailableReason(isRunning, isCurrentPlayer);
        if (reason != null) {
            return reason;
        }
        if (!atPartnerSummon) {
            return "current cell is not a partner summon cell";
        }
        if (!hasOpenPartnerOffer) {
            return "no open partner offer";
        }
        return null;
    }

    private boolean hasInteractionTag(MapCell cell, String expectedTag) {
        if (cell == null || cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }

        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if (expectedTag.equals(tag.trim())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasPendingBossEffect(GameSession gameSession, GamePlayer gamePlayer) {
        return gameBossPendingEffectMapper.countActiveByGamePlayer(gameSession.getId(), gamePlayer.getId()) > 0;
    }
}
