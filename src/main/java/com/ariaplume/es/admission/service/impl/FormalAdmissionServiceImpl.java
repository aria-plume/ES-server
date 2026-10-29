package com.ariaplume.es.admission.service.impl;

import com.ariaplume.es.admission.service.FormalAdmissionService;
import com.ariaplume.es.admission.vo.FormalAdmissionEntryVO;
import com.ariaplume.es.admission.vo.FormalAdmissionReportVO;
import com.ariaplume.es.admission.vo.FormalAdmissionSummaryVO;
import com.ariaplume.es.boss.effect.BossEffectHandler;
import com.ariaplume.es.boss.entity.BossConfig;
import com.ariaplume.es.boss.mainquest.BossMainQuestHandler;
import com.ariaplume.es.boss.mapper.BossConfigMapper;
import com.ariaplume.es.character.constant.CharacterConstants;
import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.item.effect.check.ItemCheckModifierProvider;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectHandler;
import com.ariaplume.es.item.turnstart.TurnStartEffectService;
import com.ariaplume.es.partner.constant.PartnerSkillEffectIds;
import com.ariaplume.es.partner.entity.PartnerConfig;
import com.ariaplume.es.partner.entity.PartnerSkillEffect;
import com.ariaplume.es.partner.mapper.PartnerConfigMapper;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.mapper.QuestConfigMapper;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;
import com.ariaplume.es.steal.effect.StealEffectService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class FormalAdmissionServiceImpl implements FormalAdmissionService {

    private static final String RESOURCE_ITEM = "ITEM";
    private static final String RESOURCE_CHARACTER = "CHARACTER";
    private static final String RESOURCE_QUEST = "QUEST";
    private static final String RESOURCE_PARTNER = "PARTNER";
    private static final String RESOURCE_BOSS = "BOSS";
    private static final String STATUS_READY = "READY";
    private static final String STATUS_BLOCKED = "BLOCKED";
    private static final String QUEST_IMPLEMENTED = "IMPLEMENTED";
    private static final String CHARACTER_IMPLEMENTED = "IMPLEMENTED";
    private static final Set<String> SUPPORTED_ITEM_SKILL_EFFECT_TYPES = Set.of(
            ItemConstants.ITEM_EFFECT_RESTORE_SOCIAL,
            ItemConstants.ITEM_EFFECT_TELEPORT_TO_CELL
    );
    private static final Set<String> EXTERNAL_ITEM_EFFECT_IDS = Set.of(
            "WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE",
            "SOMBRA_CRYSTAL_HEART",
            "STORYBOOK_AFTER_QUEST_MAGIC_REVEAL"
    );
    private static final Set<String> PARTIAL_BOSS_EFFECT_IDS = Set.of();
    private static final Set<String> IMPLEMENTED_PARTNER_EFFECT_IDS = Set.of(
            PartnerSkillEffectIds.PARTNER_NO_EFFECT,
            PartnerSkillEffectIds.CELESTIA_NO_PARTNER_SLOT,
            PartnerSkillEffectIds.PINKIE_PARTNER_SLOT_PLUS_3,
            PartnerSkillEffectIds.STARLIGHT_PARTNER_SLOT_PLUS_1,
            PartnerSkillEffectIds.AUTUMN_PARTNER_SLOT_PLUS_2,
            PartnerSkillEffectIds.TWILIGHT_QUEST_COMPLETE_PRESTIGE_PLUS_1,
            PartnerSkillEffectIds.TWILIGHT_ACTIVE_QUEST_LIMIT_3,
            PartnerSkillEffectIds.BIG_MAC_QUEST_COMPLETE_COINS_PLUS_2,
            PartnerSkillEffectIds.APPLEJACK_RECRUIT_PRESTIGE_COINS_SUBSTITUTE,
            PartnerSkillEffectIds.CHEESE_RECRUIT_PRESTIGE_COST_MINUS_1,
            PartnerSkillEffectIds.LYRA_PARTNER_OFFER_CARD_PLUS_1,
            PartnerSkillEffectIds.FLUTTERSHY_NOT_CONSIDERED_PARTNER_AURA,
            PartnerSkillEffectIds.DOCTOR_NOT_CONSIDERED_PARTNER_HAND_EQUIPMENT_IF_SOLO,
            PartnerSkillEffectIds.DERPY_NOT_CONSIDERED_PARTNER_MARKET_SELL_IF_SOLO,
            PartnerSkillEffectIds.DARING_NOT_CONSIDERED_PARTNER_SOLO_QUEST_PRESTIGE_PLUS_1,
            PartnerSkillEffectIds.BOND_DARING_SOLO_RECRUIT_ACCEPT_QUEST,
            PartnerSkillEffectIds.LIMESTONE_NOT_CONSIDERED_PARTNER_SOLO_QUEST_RANDOM_ITEM,
            PartnerSkillEffectIds.ZECORA_NOT_CONSIDERED_PARTNER_IGNORE_EVERFREE,
            PartnerSkillEffectIds.ROCKHOOF_NOT_CONSIDERED_PARTNER_DISCARD_SWAP_IF_SOLO,
            PartnerSkillEffectIds.BOND_LYRA_BON_BON_GAIN_PRESTIGE_2,
            PartnerSkillEffectIds.BOND_BON_BON_LYRA_GAIN_COINS_3,
            PartnerSkillEffectIds.BON_BON_ROYAL_CITY_INVESTIGATION_DIFFICULTY_MINUS_1,
            PartnerSkillEffectIds.BOND_DERPY_DOCTOR_MARKET_SELL_THRESHOLD_2,
            PartnerSkillEffectIds.BOND_PINKIE_CHEESE_RECRUIT_PRESTIGE_COST_MINUS_1,
            PartnerSkillEffectIds.BOND_CHEESE_PINKIE_RECRUIT_PRESTIGE_COST_MINUS_1,
            PartnerSkillEffectIds.BOND_LIMESTONE_PINKIE_GAIN_PRESTIGE_3,
            PartnerSkillEffectIds.BOND_DJ_OCTAVIA_SOCIAL_PLUS_1,
            PartnerSkillEffectIds.BOND_OCTAVIA_DJ_MIND_PLUS_1,
            PartnerSkillEffectIds.BOND_MAYOR_GRANNY_SOCIAL_6_SLOT_PLUS_1,
            PartnerSkillEffectIds.BOND_ZECORA_SOLO_SOCIAL_PLUS_2,
            PartnerSkillEffectIds.SPIKE_ACCEPT_QUEST_ANYWHERE_FULL_SOCIAL,
            PartnerSkillEffectIds.BOND_SPIKE_TWILIGHT_ACCEPT_QUEST_SOCIAL_2_SPEED_4,
            PartnerSkillEffectIds.BOND_CMC_GAIN_PRESTIGE_8,
            PartnerSkillEffectIds.BOND_CELESTIA_ANY_BOND_PARTNER,
            PartnerSkillEffectIds.CADANCE_DRAW_3_TREASURE_CHOOSE_1,
            PartnerSkillEffectIds.BOND_LUNA_CELESTIA_MATCH_HIGHEST_PRESTIGE,
            PartnerSkillEffectIds.BOND_CADANCE_FAMILY_MATCH_HIGHEST_PRESTIGE,
            PartnerSkillEffectIds.BOND_FLURRY_FAMILY_MATCH_HIGHEST_PRESTIGE,
            PartnerSkillEffectIds.BOND_RAINBOW_SCOOTALOO_SPEED_TO_SOCIAL,
            PartnerSkillEffectIds.RAINBOW_SONIC_RAINBOOM_GAP_JUMP,
            PartnerSkillEffectIds.BOND_TWILIGHT_M6_IMMEDIATE_WIN,
            PartnerSkillEffectIds.BOND_STARLIGHT_TRIXIE_REFORM_GAIN_PRESTIGE_5,
            PartnerSkillEffectIds.BOND_ROCKHOOF_STARSWIRL_NOT_CONSIDERED_PARTNER,
            PartnerSkillEffectIds.BOND_COZY_ENDGAME_CHECK_DIFFICULTY_MINUS_1,
            PartnerSkillEffectIds.BOND_RARITY_SWEETIE_SKILL_DIFFICULTY_MINUS_2,
            PartnerSkillEffectIds.RARITY_FASHION_DESIGN_DRAW_FASHION,
            PartnerSkillEffectIds.BOND_COCO_RARITY_SKILL_SOCIAL_COST_MINUS_1,
            PartnerSkillEffectIds.BOND_FLUTTERSHY_DISCORD_CHAOS_AS_PARTNER_BUFF,
            PartnerSkillEffectIds.BOND_TRIXIE_SUNSET_STEAL_SOCIAL_COST_2,
            PartnerSkillEffectIds.FLASH_SENTRY_UNTARGETABLE_BY_STEAL,
            PartnerSkillEffectIds.BOND_FLASH_SHINING_INVESTIGATION_SOCIAL_COST_2,
            PartnerSkillEffectIds.SHINING_INVESTIGATION_DIFFICULTY_MINUS_2,
            PartnerSkillEffectIds.BOND_SHINING_TWILIGHT_INVESTIGATION_PRESTIGE_PLUS_2,
            PartnerSkillEffectIds.SWEETIE_BELLE_FREE_REROLL_ON_FAILED_CHECK,
            PartnerSkillEffectIds.BOND_DOCTOR_DERPY_SOCIAL_SET_4,
            PartnerSkillEffectIds.BOND_DIAMOND_CMC_MIND_MINUS_1,
            PartnerSkillEffectIds.BOND_AUTUMN_FLUTTERSHY_APPLEJACK_SOCIAL_PLUS_1,
            PartnerSkillEffectIds.BOND_STARSWIRL_UNICORN_ALICORN_MAGIC_PLUS_2,
            PartnerSkillEffectIds.STARSWIRL_INVESTIGATION_SKIP_CARD_REWARD,
            PartnerSkillEffectIds.APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1,
            PartnerSkillEffectIds.SCOOTALOO_UNUSED_RESOURCE_NEXT_TURN_BONUS,
            PartnerSkillEffectIds.GRANNY_OTHER_PARTNERS_APPLE_FAMILY,
            PartnerSkillEffectIds.GRANNY_QUEST_EXCHANGE_SOCIAL_COST_MINUS_1,
            PartnerSkillEffectIds.MAYOR_DISMISS_FREE_PRESTIGE_PLUS_1,
            PartnerSkillEffectIds.TRIXIE_STEAL_FAIL_SPEED_CHECK_CANCEL_PENALTY,
            PartnerSkillEffectIds.SUNSET_STEAL_SUCCESS_PRESTIGE_PLUS_1,
            PartnerSkillEffectIds.STARLIGHT_REWRITE_HISTORY_CHOOSE_BOND_TARGET,
            PartnerSkillEffectIds.SUNSET_MASTER_SISTER_CHOICE,
            PartnerSkillEffectIds.APPLE_BLOOM_COPY_PARTNER_ACTIVE_SKILL,
            PartnerSkillEffectIds.COZY_FREE_HELL_RECRUIT_VILLAIN,
            PartnerSkillEffectIds.THORAX_REPLACE_SELF_WITH_DRAWN_PARTNER,
            PartnerSkillEffectIds.BOND_THORAX_EXTRA_DRAW_STARLIGHT_TRIXIE,
            PartnerSkillEffectIds.DIAMOND_MIND_0_STEAL_QUEST,
            PartnerSkillEffectIds.DJ_BUILDING_CHARM_CHECK_GAIN_COINS,
            PartnerSkillEffectIds.OCTAVIA_BUILDING_MIND_CHECK_GAIN_PRESTIGE,
            PartnerSkillEffectIds.COCO_NEXT_CHECK_CHARM_OR_MIND,
            PartnerSkillEffectIds.FLURRY_AUTO_ACCEPT_QUEST_IF_EMPTY_ONCE_PER_TURN
    );

    private final ItemConfigMapper itemConfigMapper;
    private final CharacterConfigMapper characterConfigMapper;
    private final CharacterSkillService characterSkillService;
    private final QuestConfigMapper questConfigMapper;
    private final PartnerConfigMapper partnerConfigMapper;
    private final PartnerSkillMapper partnerSkillMapper;
    private final BossConfigMapper bossConfigMapper;
    private final List<ItemSpecialEffectHandler> itemSpecialEffectHandlers;
    private final List<ItemCheckModifierProvider> itemCheckModifierProviders;
    private final StealEffectService stealEffectService;
    private final TurnStartEffectService turnStartEffectService;
    private final List<BossEffectHandler> bossEffectHandlers;
    private final List<BossMainQuestHandler> bossMainQuestHandlers;

    public FormalAdmissionServiceImpl(ItemConfigMapper itemConfigMapper,
                                      CharacterConfigMapper characterConfigMapper,
                                      CharacterSkillService characterSkillService,
                                      QuestConfigMapper questConfigMapper,
                                      PartnerConfigMapper partnerConfigMapper,
                                      PartnerSkillMapper partnerSkillMapper,
                                      BossConfigMapper bossConfigMapper,
                                      List<ItemSpecialEffectHandler> itemSpecialEffectHandlers,
                                      List<ItemCheckModifierProvider> itemCheckModifierProviders,
                                      StealEffectService stealEffectService,
                                      TurnStartEffectService turnStartEffectService,
                                      List<BossEffectHandler> bossEffectHandlers,
                                      List<BossMainQuestHandler> bossMainQuestHandlers) {
        this.itemConfigMapper = itemConfigMapper;
        this.characterConfigMapper = characterConfigMapper;
        this.characterSkillService = characterSkillService;
        this.questConfigMapper = questConfigMapper;
        this.partnerConfigMapper = partnerConfigMapper;
        this.partnerSkillMapper = partnerSkillMapper;
        this.bossConfigMapper = bossConfigMapper;
        this.itemSpecialEffectHandlers = itemSpecialEffectHandlers;
        this.itemCheckModifierProviders = itemCheckModifierProviders;
        this.stealEffectService = stealEffectService;
        this.turnStartEffectService = turnStartEffectService;
        this.bossEffectHandlers = bossEffectHandlers;
        this.bossMainQuestHandlers = bossMainQuestHandlers;
    }

    @Override
    public FormalAdmissionReportVO inspectFormalReadiness() {
        List<FormalAdmissionEntryVO> entries = new ArrayList<>();
        entries.addAll(inspectItems());
        entries.addAll(inspectCharacters());
        entries.addAll(inspectQuests());
        entries.addAll(inspectPartners());
        entries.addAll(inspectBosses());
        return new FormalAdmissionReportVO(
                entries.stream().allMatch(entry -> Boolean.TRUE.equals(entry.getReady())),
                summarize(entries),
                entries
        );
    }

    private List<FormalAdmissionEntryVO> inspectItems() {
        Set<String> implementedEffectIds = implementedItemEffectIds();
        List<FormalAdmissionEntryVO> entries = new ArrayList<>();
        for (ItemConfig item : itemConfigMapper.selectEnabledAll()) {
            List<String> blockers = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            String specialEffectId = normalize(item.getSpecialEffectId());
            String effectType = normalize(item.getEffectType());
            if (isTodo(specialEffectId)) {
                blockers.add("special effect is TODO: " + specialEffectId);
            } else if (!specialEffectId.isEmpty() && !implementedEffectIds.contains(specialEffectId)) {
                blockers.add("special effect has no implemented handler: " + specialEffectId);
            }
            if (!effectType.isEmpty() && !SUPPORTED_ITEM_SKILL_EFFECT_TYPES.contains(effectType)) {
                blockers.add("skill effect type is unsupported: " + effectType);
            }
            if ("SHOP".equals(normalize(item.getDeckType()))
                    && (item.getBuyPrice() == null || item.getSellPrice() == null)) {
                warnings.add("shop item should have buy and sell prices");
            }
            entries.add(entry(
                    RESOURCE_ITEM,
                    item.getId(),
                    item.getItemTag(),
                    item.getItemName(),
                    item.getDeckType(),
                    blockers,
                    warnings
            ));
        }
        return entries;
    }

    private List<FormalAdmissionEntryVO> inspectCharacters() {
        Set<String> implementedCharacterEffectIds = normalizeAll(characterSkillService.implementedEffectIds());
        List<FormalAdmissionEntryVO> entries = new ArrayList<>();
        for (CharacterConfig character : characterConfigMapper.selectEnabledAll()) {
            List<String> blockers = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            if (!CharacterConstants.CHARACTER_TYPE_INITIAL.equals(character.getCharacterType())) {
                blockers.add("character is not an initial character: " + character.getCharacterType());
            }
            String implementationStatus = normalize(character.getImplementationStatus());
            if (!CHARACTER_IMPLEMENTED.equals(implementationStatus)) {
                blockers.add("character skill implementation status is not IMPLEMENTED: " + implementationStatus);
            }
            String skillEffectId = normalize(character.getSkillEffectId());
            if (isTodo(skillEffectId)) {
                blockers.add("character skill is TODO: " + character.getCode() + "=" + character.getSkillEffectId());
            } else if (!skillEffectId.isEmpty() && !implementedCharacterEffectIds.contains(skillEffectId)) {
                blockers.add("character skill has no implemented handler: " + character.getCode() + "=" + character.getSkillEffectId());
            } else if (skillEffectId.isEmpty() && !isBlank(character.getSkillText())) {
                blockers.add("character has skill text but no structured skill effect");
            }
            if (isBlank(character.getSkillText())) {
                warnings.add("character skill text is empty");
            }
            entries.add(entry(
                    RESOURCE_CHARACTER,
                    character.getId(),
                    character.getCode(),
                    character.getName(),
                    character.getCharacterType(),
                    blockers,
                    warnings
            ));
        }
        return entries;
    }

    private List<FormalAdmissionEntryVO> inspectQuests() {
        List<FormalAdmissionEntryVO> entries = new ArrayList<>();
        for (QuestConfig quest : questConfigMapper.selectAllForAdmission()) {
            List<String> blockers = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            String implementationStatus = normalize(quest.getImplementationStatus());
            if (!QUEST_IMPLEMENTED.equals(implementationStatus)) {
                blockers.add("quest implementation status is not IMPLEMENTED: " + implementationStatus);
            }
            if (quest.getEnabled() == null || quest.getEnabled() != 1) {
                blockers.add("quest is disabled and will not enter formal deck");
            }
            if (isTodo(quest.getTriggerType()) || isTodo(quest.getImplementationNote())) {
                blockers.add("quest still contains TODO marker");
            }
            if (isBlank(quest.getQuestPoolType())) {
                warnings.add("quest pool type is empty");
            }
            if (isBlank(quest.getTriggerType())) {
                warnings.add("quest trigger type is empty");
            }
            entries.add(entry(
                    RESOURCE_QUEST,
                    quest.getId(),
                    quest.getQuestCode(),
                    quest.getQuestName(),
                    quest.getQuestPoolType(),
                    blockers,
                    warnings
            ));
        }
        return entries;
    }

    private List<FormalAdmissionEntryVO> inspectPartners() {
        Map<Long, List<PartnerSkillEffect>> skillsByPartnerId = groupSkillsByPartnerId();
        List<FormalAdmissionEntryVO> entries = new ArrayList<>();
        for (PartnerConfig partner : partnerConfigMapper.selectEnabledAll()) {
            List<String> blockers = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            List<PartnerSkillEffect> skills = skillsByPartnerId.getOrDefault(partner.getId(), List.of());
            for (PartnerSkillEffect skill : skills) {
                String effectId = normalize(skill.getEffectId());
                if (isTodo(effectId)) {
                    blockers.add("partner skill is TODO: " + formatSkill(skill));
                } else if (!IMPLEMENTED_PARTNER_EFFECT_IDS.contains(effectId)) {
                    blockers.add("partner skill has no implemented handler: " + formatSkill(skill));
                }
            }
            if (skills.isEmpty() && hasSkillText(partner)) {
                warnings.add("partner has skill text but no structured skill effect");
            }
            if (isBlank(partner.getSourceDeck())) {
                warnings.add("partner source deck is empty");
            }
            entries.add(entry(
                    RESOURCE_PARTNER,
                    partner.getId(),
                    partner.getPartnerCode(),
                    partner.getPartnerName(),
                    partner.getSourceDeck(),
                    blockers,
                    warnings
            ));
        }
        return entries;
    }

    private List<FormalAdmissionEntryVO> inspectBosses() {
        Set<String> implementedEffectIds = implementedBossEffectIds();
        Set<String> placeholderEffectIds = placeholderBossEffectIds();
        Set<String> implementedMainQuestTypes = implementedBossMainQuestTypes();
        List<FormalAdmissionEntryVO> entries = new ArrayList<>();
        for (BossConfig boss : bossConfigMapper.selectEnabled()) {
            List<String> blockers = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            checkBossEffect("suppression", boss.getSuppressionEffectId(), implementedEffectIds, placeholderEffectIds, blockers, warnings);
            checkBossEffect("benefit", boss.getBenefitEffectId(), implementedEffectIds, placeholderEffectIds, blockers, warnings);
            String mainQuestType = normalize(boss.getMainQuestType());
            if (!mainQuestType.isEmpty() && !implementedMainQuestTypes.contains(mainQuestType)) {
                blockers.add("boss main quest has no implemented handler: " + mainQuestType);
            }
            if (boss.getDefeatRewardPrestige() == null && boss.getDefeatRewardCoins() == null) {
                warnings.add("boss defeat reward numeric fields are empty");
            }
            entries.add(entry(
                    RESOURCE_BOSS,
                    boss.getId(),
                    boss.getBossCode(),
                    boss.getBossName(),
                    boss.getMainQuestType(),
                    blockers,
                    warnings
            ));
        }
        return entries;
    }

    private void checkBossEffect(String label,
                                 String rawEffectId,
                                 Set<String> implementedEffectIds,
                                 Set<String> placeholderEffectIds,
                                 List<String> blockers,
                                 List<String> warnings) {
        String effectId = normalize(rawEffectId);
        if (effectId.isEmpty()) {
            return;
        }
        if (!implementedEffectIds.contains(effectId)) {
            blockers.add("boss " + label + " effect has no implemented handler: " + effectId);
            return;
        }
        if (placeholderEffectIds.contains(effectId)) {
            blockers.add("boss " + label + " effect is still placeholder: " + effectId);
        }
        if (PARTIAL_BOSS_EFFECT_IDS.contains(effectId)) {
            warnings.add("boss " + label + " effect is implemented as partial rule: " + effectId);
        }
    }

    private Set<String> implementedItemEffectIds() {
        Set<String> effectIds = new HashSet<>(EXTERNAL_ITEM_EFFECT_IDS);
        for (ItemSpecialEffectHandler handler : itemSpecialEffectHandlers) {
            effectIds.add(normalize(handler.effectId()));
        }
        for (ItemCheckModifierProvider provider : itemCheckModifierProviders) {
            effectIds.add(normalize(provider.effectId()));
        }
        effectIds.addAll(normalizeAll(stealEffectService.implementedEffectIds()));
        effectIds.addAll(normalizeAll(turnStartEffectService.implementedEffectIds()));
        effectIds.remove("");
        return effectIds;
    }

    private Set<String> implementedBossEffectIds() {
        Set<String> effectIds = new HashSet<>();
        for (BossEffectHandler handler : bossEffectHandlers) {
            effectIds.add(normalize(handler.effectId()));
        }
        effectIds.remove("");
        return effectIds;
    }

    private Set<String> placeholderBossEffectIds() {
        Set<String> effectIds = new HashSet<>();
        for (BossEffectHandler handler : bossEffectHandlers) {
            if (handler.getClass().getSimpleName().contains("Placeholder")) {
                effectIds.add(normalize(handler.effectId()));
            }
        }
        return effectIds;
    }

    private Set<String> implementedBossMainQuestTypes() {
        Set<String> mainQuestTypes = new HashSet<>();
        for (BossMainQuestHandler handler : bossMainQuestHandlers) {
            mainQuestTypes.add(normalize(handler.mainQuestType()));
        }
        mainQuestTypes.remove("");
        return mainQuestTypes;
    }

    private Map<Long, List<PartnerSkillEffect>> groupSkillsByPartnerId() {
        Map<Long, List<PartnerSkillEffect>> result = new HashMap<>();
        for (PartnerSkillEffect skill : partnerSkillMapper.selectEnabledConfigEffects()) {
            result.computeIfAbsent(skill.getPartnerId(), key -> new ArrayList<>()).add(skill);
        }
        return result;
    }

    private List<FormalAdmissionSummaryVO> summarize(List<FormalAdmissionEntryVO> entries) {
        Map<String, List<FormalAdmissionEntryVO>> byResourceType = new HashMap<>();
        for (FormalAdmissionEntryVO entry : entries) {
            byResourceType.computeIfAbsent(entry.getResourceType(), key -> new ArrayList<>()).add(entry);
        }
        List<FormalAdmissionSummaryVO> summaries = new ArrayList<>();
        for (String resourceType : List.of(RESOURCE_ITEM, RESOURCE_CHARACTER, RESOURCE_QUEST, RESOURCE_PARTNER, RESOURCE_BOSS)) {
            List<FormalAdmissionEntryVO> typedEntries = byResourceType.getOrDefault(resourceType, List.of());
            int readyCount = 0;
            int warningCount = 0;
            for (FormalAdmissionEntryVO entry : typedEntries) {
                if (Boolean.TRUE.equals(entry.getReady())) {
                    readyCount++;
                }
                if (!entry.getWarnings().isEmpty()) {
                    warningCount++;
                }
            }
            summaries.add(new FormalAdmissionSummaryVO(
                    resourceType,
                    typedEntries.size(),
                    readyCount,
                    typedEntries.size() - readyCount,
                    warningCount
            ));
        }
        return summaries;
    }

    private FormalAdmissionEntryVO entry(String resourceType,
                                         Long resourceId,
                                         String resourceCode,
                                         String resourceName,
                                         String deckType,
                                         List<String> blockers,
                                         List<String> warnings) {
        boolean ready = blockers.isEmpty();
        return new FormalAdmissionEntryVO(
                resourceType,
                resourceId,
                resourceCode,
                resourceName,
                deckType,
                ready ? STATUS_READY : STATUS_BLOCKED,
                ready,
                blockers,
                warnings
        );
    }

    private String formatSkill(PartnerSkillEffect skill) {
        return skill.getPartnerCode()
                + "/"
                + skill.getSkillType()
                + "#"
                + skill.getSkillSlot()
                + "="
                + skill.getEffectId();
    }

    private boolean hasSkillText(PartnerConfig partner) {
        return !isBlank(partner.getSkillOne()) || !isBlank(partner.getSkillTwo()) || !isBlank(partner.getBondSkill());
    }

    private Set<String> normalizeAll(Set<String> rawValues) {
        Set<String> normalized = new HashSet<>();
        if (rawValues == null) {
            return normalized;
        }
        for (String rawValue : rawValues) {
            normalized.add(normalize(rawValue));
        }
        return normalized;
    }

    private boolean isTodo(String text) {
        return text != null && text.toUpperCase(Locale.ROOT).contains("TODO");
    }

    private boolean isBlank(String text) {
        return text == null || text.isBlank();
    }

    private String normalize(String text) {
        return text == null ? "" : text.trim().toUpperCase(Locale.ROOT);
    }
}
