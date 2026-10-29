package com.ariaplume.es.rule.condition.impl;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.entity.MapEdge;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.history.service.GameHistoryService;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.entity.QuestPointConfig;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.mapper.QuestPointConfigMapper;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import com.ariaplume.es.rule.condition.ConditionCheckResult;
import com.ariaplume.es.rule.condition.ConditionChecker;
import com.ariaplume.es.rule.prestige.EquivalentPrestigeService;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import org.springframework.stereotype.Service;

@Service
public class ConditionCheckerImpl implements ConditionChecker {

    private static final String PARTNER_REQUIREMENT_ANY = "ANY";
    private static final String PARTNER_REQUIREMENT_NONE = "NONE";
    private static final String PLAYER_RELATION_SAME_CELL_WITH_HIGHEST_EQUIVALENT_PRESTIGE = "SAME_CELL_WITH_HIGHEST_EQUIVALENT_PRESTIGE";
    private static final String PLAYER_RELATION_LOWEST_EQUIVALENT_PRESTIGE_WITH_ANY_OVER_10 = "LOWEST_EQUIVALENT_PRESTIGE_WITH_ANY_OVER_10";
    private static final String PLAYER_RELATION_COINS_AT_LEAST_10 = "COINS_AT_LEAST_10";
    private static final String PLAYER_RELATION_ACTIVE_ALICORN_PARTNERS_AT_LEAST_3 = "ACTIVE_ALICORN_PARTNERS_AT_LEAST_3";
    private static final String PLAYER_RELATION_OWNED_PARTNERS_AT_LEAST_6_AND_EQUIV_GT_20 =
            "OWNED_PARTNERS_AT_LEAST_6_AND_EQUIV_GT_20";
    private static final String PLAYER_RELATION_ACTIVE_MAGIC_PANEL_SUM_WITH_PLUS_2_AT_LEAST_18 =
            "ACTIVE_MAGIC_PANEL_SUM_WITH_PLUS_2_AT_LEAST_18";
    private static final int HIGH_EQUIVALENT_PRESTIGE_THRESHOLD = 10;
    private static final int TREASURE_EQUIVALENT_PRESTIGE_THRESHOLD = 20;
    private static final int REQUIRED_PARTNER_COUNT_6 = 6;
    private static final int REQUIRED_ALICORN_PARTNER_COUNT_3 = 3;
    private static final int REQUIRED_COINS_10 = 10;
    private static final int REQUIRED_MAGIC_PANEL_SUM_18 = 18;
    private static final int UNFINISHED_MAGIC_BONUS = 2;
    private static final String REQUIRED_ABILITY_EVERFREE = "EVERFREE";

    private final PlayerItemMapper playerItemMapper;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final CharacterConfigMapper characterConfigMapper;
    private final PartnerSkillRuleService partnerSkillRuleService;
    private final TeamAttributeService teamAttributeService;
    private final MapCellMapper mapCellMapper;
    private final QuestPointConfigMapper questPointConfigMapper;
    private final GameHistoryService gameHistoryService;
    private final EquivalentPrestigeService equivalentPrestigeService;

    public ConditionCheckerImpl(PlayerItemMapper playerItemMapper,
                                PlayerPartnerMapper playerPartnerMapper,
                                CharacterConfigMapper characterConfigMapper,
                                PartnerSkillRuleService partnerSkillRuleService,
                                TeamAttributeService teamAttributeService,
                                MapCellMapper mapCellMapper,
                                QuestPointConfigMapper questPointConfigMapper,
                                GameHistoryService gameHistoryService,
                                EquivalentPrestigeService equivalentPrestigeService) {
        this.playerItemMapper = playerItemMapper;
        this.playerPartnerMapper = playerPartnerMapper;
        this.characterConfigMapper = characterConfigMapper;
        this.partnerSkillRuleService = partnerSkillRuleService;
        this.teamAttributeService = teamAttributeService;
        this.mapCellMapper = mapCellMapper;
        this.questPointConfigMapper = questPointConfigMapper;
        this.gameHistoryService = gameHistoryService;
        this.equivalentPrestigeService = equivalentPrestigeService;
    }

    @Override
    public boolean hasOwnedItem(Long gameId, Long playerId, Long itemId) {
        if (itemId == null) {
            return true;
        }
        return playerItemMapper.countOwnedItem(gameId, playerId, itemId) > 0;
    }

    @Override
    public ConditionCheckResult checkMapEdge(GamePlayer gamePlayer, MapEdge mapEdge) {
        if (mapEdge == null) {
            return ConditionCheckResult.passed();
        }

        if (isEverfreeRequirement(mapEdge.getRequiredAbility())
                && !partnerSkillRuleService.ignoresMapEdgeRequirement(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                mapEdge.getRequiredAbility()
        )) {
            return ConditionCheckResult.failed("passing this edge requires Everfree immunity");
        }

        if (mapEdge.getRequiredItemId() == null) {
            return ConditionCheckResult.passed();
        }

        if (!hasOwnedItem(gamePlayer.getGameId(), gamePlayer.getId(), mapEdge.getRequiredItemId())) {
            return ConditionCheckResult.failed("passing this edge requires item id " + mapEdge.getRequiredItemId());
        }

        return ConditionCheckResult.passed();
    }

    @Override
    public ConditionCheckResult checkQuest(GamePlayer gamePlayer,
                                           QuestConfig questConfig,
                                           Integer currentSocialPoints) {
        MapCell currentCell = mapCellMapper.selectById(gamePlayer.getCurrentCellId());
        if (questConfig.getRequiredCellId() != null
                && !questConfig.getRequiredCellId().equals(gamePlayer.getCurrentCellId())) {
            return ConditionCheckResult.failed("quest must be completed at cell " + questConfig.getRequiredCellId());
        }

        if (hasText(questConfig.getRequiredCellTag())
                && !hasInteractionTag(currentCell, questConfig.getRequiredCellTag())) {
            return ConditionCheckResult.failed("quest requires cell tag " + questConfig.getRequiredCellTag());
        }

        if (hasText(questConfig.getRequiredQuestPointCode())
                && !matchesQuestPointCode(currentCell, questConfig.getRequiredQuestPointCode())) {
            return ConditionCheckResult.failed("quest requires quest point " + questConfig.getRequiredQuestPointCode());
        }

        if (hasText(questConfig.getRequiredHistoryCellTag())
                && !gameHistoryService.hasArrivedCellWithTag(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                questConfig.getRequiredHistoryCellTag().trim()
        )) {
            return ConditionCheckResult.failed("quest requires previous arrival at " + questConfig.getRequiredHistoryCellTag());
        }

        boolean submitItemQuest = QuestTriggerTypes.SUBMIT_ITEM.equals(questConfig.getTriggerType());
        boolean fullSocialCheckQuest = QuestTriggerTypes.FULL_SOCIAL_CHECK.equals(questConfig.getTriggerType());
        if (!submitItemQuest
                && questConfig.getRequiredItemId() != null
                && !hasOwnedItem(gamePlayer.getGameId(), gamePlayer.getId(), questConfig.getRequiredItemId())) {
            return ConditionCheckResult.failed("quest requires item id " + questConfig.getRequiredItemId());
        }

        if (!submitItemQuest
                && hasText(questConfig.getRequiredItemCategory())
                && playerItemMapper.countOwnedItemByCategory(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                questConfig.getRequiredItemCategory().trim()
        ) <= 0) {
            return ConditionCheckResult.failed("quest requires item category " + questConfig.getRequiredItemCategory());
        }

        if (hasText(questConfig.getRequiredAttributeType()) && questConfig.getRequiredAttributeValue() != null) {
            String attributeType = questConfig.getRequiredAttributeType().trim().toUpperCase();
            int teamAttribute = teamAttributeService.resolveBestAttribute(
                    gamePlayer.getGameId(),
                    gamePlayer.getId(),
                    gamePlayer.getInitialCharacterId(),
                    attributeType
            );
            if (teamAttribute < questConfig.getRequiredAttributeValue()) {
                return ConditionCheckResult.failed(
                        "quest requires team " + attributeType + " >= " + questConfig.getRequiredAttributeValue()
                );
            }
        }

        if (PARTNER_REQUIREMENT_ANY.equals(questConfig.getRequiredPartnerMode())
                && playerPartnerMapper.countActiveConsideredByGameAndPlayer(gamePlayer.getGameId(), gamePlayer.getId()) <= 0) {
            return ConditionCheckResult.failed("quest requires at least one partner");
        }

        if (PARTNER_REQUIREMENT_NONE.equals(questConfig.getRequiredPartnerMode())
                && playerPartnerMapper.countActiveConsideredByGameAndPlayer(gamePlayer.getGameId(), gamePlayer.getId()) > 0) {
            return ConditionCheckResult.failed("quest requires no partners");
        }

        if (PLAYER_RELATION_SAME_CELL_WITH_HIGHEST_EQUIVALENT_PRESTIGE.equals(questConfig.getRequiredPlayerRelation())
                && !equivalentPrestigeService.isSameCellWithHighestInGame(gamePlayer.getGameId(), gamePlayer.getId())) {
            return ConditionCheckResult.failed("quest requires same cell with highest equivalent prestige player");
        }

        if (PLAYER_RELATION_LOWEST_EQUIVALENT_PRESTIGE_WITH_ANY_OVER_10.equals(questConfig.getRequiredPlayerRelation())) {
            if (!equivalentPrestigeService.hasAnyGreaterThan(gamePlayer.getGameId(), HIGH_EQUIVALENT_PRESTIGE_THRESHOLD)) {
                return ConditionCheckResult.failed("quest requires a player with equivalent prestige greater than 10");
            }
            if (!equivalentPrestigeService.isLowestInGame(gamePlayer.getGameId(), gamePlayer.getId())) {
                return ConditionCheckResult.failed("quest requires lowest equivalent prestige");
            }
        }

        if (PLAYER_RELATION_COINS_AT_LEAST_10.equals(questConfig.getRequiredPlayerRelation())
                && safeInt(gamePlayer.getCoins()) < REQUIRED_COINS_10) {
            return ConditionCheckResult.failed("quest requires at least 10 coins");
        }

        if (PLAYER_RELATION_ACTIVE_ALICORN_PARTNERS_AT_LEAST_3.equals(questConfig.getRequiredPlayerRelation())
                && playerPartnerMapper.countActiveAlicornPartners(
                gamePlayer.getGameId(),
                gamePlayer.getId()
        ) < REQUIRED_ALICORN_PARTNER_COUNT_3) {
            return ConditionCheckResult.failed("quest requires three active alicorn partners");
        }

        if (PLAYER_RELATION_OWNED_PARTNERS_AT_LEAST_6_AND_EQUIV_GT_20.equals(questConfig.getRequiredPlayerRelation())) {
            if (playerPartnerMapper.countOwnedByGameAndPlayer(
                    gamePlayer.getGameId(),
                    gamePlayer.getId()
            ) < REQUIRED_PARTNER_COUNT_6) {
                return ConditionCheckResult.failed("quest requires six owned partners");
            }
            if (equivalentPrestigeService.calculate(
                    gamePlayer.getGameId(),
                    gamePlayer.getId()
            ).getTotalPrestige() <= TREASURE_EQUIVALENT_PRESTIGE_THRESHOLD) {
                return ConditionCheckResult.failed("quest requires equivalent prestige greater than 20");
            }
        }

        if (PLAYER_RELATION_ACTIVE_MAGIC_PANEL_SUM_WITH_PLUS_2_AT_LEAST_18.equals(questConfig.getRequiredPlayerRelation())
                && playerPartnerMapper.sumActiveMagicPanelWithQuestBonus(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                UNFINISHED_MAGIC_BONUS
        ) < REQUIRED_MAGIC_PANEL_SUM_18) {
            return ConditionCheckResult.failed("quest requires active magic panel partner total at least 18");
        }

        if (!fullSocialCheckQuest && Integer.valueOf(1).equals(questConfig.getRequireFullSocial())) {
            CharacterConfig characterConfig = characterConfigMapper.selectById(gamePlayer.getInitialCharacterId());
            int maxSocial = characterConfig == null || characterConfig.getAttrSocial() == null
                    ? 0
                    : characterConfig.getAttrSocial();
            if (currentSocialPoints == null || !currentSocialPoints.equals(maxSocial)) {
                return ConditionCheckResult.failed("quest requires full social points");
            }
        }

        return ConditionCheckResult.passed();
    }

    private boolean isEverfreeRequirement(String requiredAbility) {
        if (!hasText(requiredAbility)) {
            return false;
        }
        String normalized = requiredAbility.trim();
        return REQUIRED_ABILITY_EVERFREE.equalsIgnoreCase(normalized);
    }

    private boolean hasInteractionTag(MapCell cell, String expectedTag) {
        if (cell == null || !hasText(cell.getInteractionTags()) || !hasText(expectedTag)) {
            return false;
        }
        String normalizedExpectedTag = expectedTag.trim();
        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if (normalizedExpectedTag.equalsIgnoreCase(tag.trim())) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesQuestPointCode(MapCell currentCell, String requiredQuestPointCode) {
        if (currentCell == null || currentCell.getMapId() == null || currentCell.getId() == null) {
            return false;
        }
        QuestPointConfig questPointConfig = questPointConfigMapper.selectEnabledByMapAndCell(
                currentCell.getMapId(),
                currentCell.getId()
        );
        return questPointConfig != null
                && hasText(questPointConfig.getPointCode())
                && questPointConfig.getPointCode().equalsIgnoreCase(requiredQuestPointCode.trim());
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
