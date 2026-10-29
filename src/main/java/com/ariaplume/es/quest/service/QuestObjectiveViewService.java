package com.ariaplume.es.quest.service;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.common.localization.ChineseTextMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.history.service.GameHistoryService;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.quest.entity.PlayerQuest;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.mapper.QuestConfigMapper;
import com.ariaplume.es.quest.mapper.QuestPresentationMapper;
import com.ariaplume.es.quest.vo.*;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import com.ariaplume.es.rule.condition.ConditionChecker;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.BadSqlGrammarException;

import java.util.*;

/** 将既有配置与结算证据适配为目标列表；不调用触发器或结算服务。 */
@Service
public class QuestObjectiveViewService {
    private static final Map<String, String> ACTION_TEXT = Map.ofEntries(
            Map.entry("WORK", "打工成功"), Map.entry("RECRUIT_PARTNER", "招募伙伴"),
            Map.entry("SOCIAL_CHECK", "任务判定成功"), Map.entry("FULL_SOCIAL_CHECK", "任务判定成功"),
            Map.entry("SUBMIT_ITEM", "提交道具"), Map.entry("PAY_RESOURCE", "完成资源支付或交换"),
            Map.entry("ARRIVE_QUEST_POINT", "到达任务地点"),
            Map.entry("ARRIVE_QUEST_POINT_WITH_PARTNER", "携带伙伴到达任务地点"),
            Map.entry("STAY_END_TURN", "在任务地点结束回合"), Map.entry("ANY_CHECK", "进行判定"),
            Map.entry("MOVE_ONE_STEP", "移动"), Map.entry("STEAL_ATTEMPT", "发起偷窃"),
            Map.entry("SHOP_SPEND_COINS", "购买道具消费金币"), Map.entry("QUEST_EXCHANGE", "完成任务交换"),
            Map.entry("QUEST_DUEL", "任务对决获胜"), Map.entry("RELEASE_BOSS", "释放反派"),
            Map.entry("INVESTIGATION_SUCCESS", "调查成功"), Map.entry("QUEST_COMPLETED", "完成其他任务"),
            Map.entry("TREASURE_STATE_CHECK", "满足宝藏任务条件并完成结算"));
    private static final Map<String, String> PLACE_TEXT = Map.ofEntries(
            Map.entry("STATION", "任意车站"), Map.entry("WEATHER_FACTORY", "天气工厂"),
            Map.entry("CRYSTAL_MARKET", "水晶集市"), Map.entry("SWEET_APPLE_ACRES", "甜苹果园"),
            Map.entry("EVERFREE", "无尽之森"), Map.entry("CITY_HALL", "市政厅"),
            Map.entry("ROYAL_CITY", "皇城"), Map.entry("TREE_OF_HARMONY", "谐律之树"),
            Map.entry("CANTERLOT_BANQUET_HALL", "中心城宴会厅"), Map.entry("GRIFFONSTONE", "狮鹫岩"),
            Map.entry("YAKYAKISTAN", "牦牦斯坦"), Map.entry("HIPPOGRIFF_KINGDOM", "骏鹰王国"),
            Map.entry("DRAGON_LANDS", "巨龙之地"), Map.entry("OLD_CASTLE", "旧城堡"),
            Map.entry("TWILIGHT_CASTLE", "暮光城堡"), Map.entry("PONYVILLE_BUILDING", "小马谷任务建筑"),
            Map.entry("RAINBOW_DASH_HOUSE", "云宝家"), Map.entry("FLUTTERSHY_COTTAGE", "小蝶家"),
            Map.entry("SUGARCUBE_CORNER", "方糖屋"), Map.entry("ZECORA_HUT", "泽可拉小屋"),
            Map.entry("PONYVILLE_SHOP", "小马谷集市"), Map.entry("MANEHATTAN", "马哈顿"),
            Map.entry("MANEHATTAN_HIGH_END", "马哈顿高档场所"), Map.entry("SHOP", "任意商店"),
            Map.entry("CRYSTAL_CASTLE", "水晶城堡"), Map.entry("CANTERLOT_TRAIN_STATION", "中心城火车站"),
            Map.entry("APPLELOOSA", "苹果鲁萨"), Map.entry("BALTIMARE", "巴尔的马"),
            Map.entry("EQUALITY_TOWN", "平等镇"), Map.entry("FRIENDSHIP_SCHOOL", "友谊学院"),
            Map.entry("CRYSTAL_EMPIRE_STADIUM", "水晶帝国运动场"), Map.entry("RARITY_BOUTIQUE", "时装店"),
            Map.entry("RAINBOW_FALLS_MARKET", "彩虹瀑布集市"), Map.entry("LAS_PEGASUS", "天马维加斯"),
            Map.entry("TARTARUS", "地狱"), Map.entry("HELL", "地狱"),
            Map.entry("CRYSTAL_STADIUM", "水晶帝国运动场"), Map.entry("FASHION_SHOP", "时装店"),
            Map.entry("M6_HOME", "六位主角的家"));
    private final QuestPresentationMapper evidenceMapper;
    private final QuestConfigMapper configMapper;
    private final GamePlayerMapper playerMapper;
    private final MapCellMapper cellMapper;
    private final ConditionChecker conditionChecker;
    private final GameHistoryService historyService;
    private final TeamAttributeService teamAttributeService;
    private final CharacterConfigMapper characterConfigMapper;

    public QuestObjectiveViewService(QuestPresentationMapper evidenceMapper, QuestConfigMapper configMapper,
                                     GamePlayerMapper playerMapper, MapCellMapper cellMapper,
                                     ConditionChecker conditionChecker, GameHistoryService historyService,
                                     TeamAttributeService teamAttributeService, CharacterConfigMapper characterConfigMapper) {
        this.evidenceMapper = evidenceMapper;
        this.configMapper = configMapper;
        this.playerMapper = playerMapper;
        this.cellMapper = cellMapper;
        this.conditionChecker = conditionChecker;
        this.historyService = historyService;
        this.teamAttributeService = teamAttributeService;
        this.characterConfigMapper = characterConfigMapper;
    }

    public QuestObjectivePresentation describe(Long gameId, Long playerId, Long playerQuestId) {
        PlayerQuest quest = requireOwnedQuest(gameId, playerId, playerQuestId);
        QuestConfig config = configMapper.selectById(quest.getQuestId());
        if (config == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "任务配置不存在：" + quest.getQuestId());
        }
        GamePlayer player = playerMapper.selectById(playerId);
        List<QuestConditionVO> conditions = conditions(gameId, player, config);
        List<QuestObjectiveVO> goals = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        String code = config.getQuestCode();
        String mode = config.getProgressMode();
        int target = effectiveTarget(gameId, player, config);
        int current = integer(quest.getProgress());
        // 移动任务已完成时，保存的进度即结算时满足的有效目标量，奖励后属性变化不能撤销完成。
        if ("MOVE_STEP_COUNT".equals(mode) && "COMPLETED".equals(quest.getStatus())) {
            target = Math.min(target, current);
        }

        if (ContinuousQuestSettlementService.QUEST_CODE.equals(code)) {
            conditions = new ArrayList<>(conditions);
            var character = characterConfigMapper.selectById(player.getInitialCharacterId());
            if (character == null) throw new BusinessException(ErrorCode.CHARACTER_NOT_FOUND);
            conditions.add(new QuestConditionVO("FULL_SOCIAL", "每次发起新判定时社交点必须满，并消耗全部社交点",
                    Objects.equals(player.getCurrentSocialPoints(), character.getAttrSocial())));
            conditions.add(new QuestConditionVO("TASK_ACTIVE", "任务仍在进行中", "IN_PROGRESS".equals(quest.getStatus())));
            QuestPresentationMapper.ContinuousEvidence evidence;
            try {
                evidence = evidenceMapper.selectContinuousEvidence(playerQuestId);
            } catch (BadSqlGrammarException exception) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "074 持续任务结算记录结构缺失，请核对持续任务增量迁移");
            }
            int successes = evidence.successCount();
            boolean historyComplete = evidence.unknownCount() == 0 && current == successes;
            goals.add(new QuestObjectiveVO("REWARDED_SUCCESS", "持续任务：至少成功照顾一次（每次新判定成功分别领奖）",
                    successes > 0, successes, 1, "次", successes > 0 ? true : null,
                    historyComplete || successes > 0));
            if (!historyComplete) notes.add("旧最终判定未记录持续任务结果，或旧进度缺少可核对的判定记录；次数只表示新版已记录次数，不猜测历史，也不补发奖励。");
            return new QuestObjectivePresentation(goals, conditions, historyComplete ? "READY" : "PARTIAL", notes,
                    new ContinuousQuestVO(true, successes, evidence.retainedCount(), evidence.finalCount() - evidence.unknownCount(),
                            evidence.unknownCount(), historyComplete, evidence.lastResolution()));
        } else if (code != null && Set.of("OFFICIAL_QUEST_023", "OFFICIAL_QUEST_050", "OFFICIAL_QUEST_052").contains(code)) {
            QuestPresentationMapper.EventEvidence evidence = requirePilotEvidence(quest, config);
            String text = switch (code) {
                case "OFFICIAL_QUEST_023" -> "在任意车站提交一个食品";
                case "OFFICIAL_QUEST_050" -> "在天气工厂打工成功一次";
                default -> "在水晶集市购买道具累计消费5金币";
            };
            goals.add(goal("EVENT_1", text, evidence.currentValue(), evidence.targetCount(),
                    "OFFICIAL_QUEST_052".equals(code) ? "金币" : "次"));
        } else if (!hasText(config.getTriggerType()) || !ACTION_TEXT.containsKey(config.getTriggerType())) {
            goals.add(new QuestObjectiveVO("UNSUPPORTED_RULE", "该任务尚无可靠的目标展示规则", false,
                    null, null, null, null, false));
            notes.add("不解析任务描述猜测目标；需要补充明确配置或规则映射：" + code);
            return new QuestObjectivePresentation(goals, conditions, "UNSUPPORTED", notes);
        } else {
            List<String> keys = keys(config.getRequiredSuccessAttributes());
            Map<String, Boolean> checks = new HashMap<>();
            for (var row : evidenceMapper.selectChecks(playerQuestId)) {
                checks.merge(row.attributeType().toUpperCase(Locale.ROOT), row.success(), Boolean::logicalOr);
            }
            boolean attempts = Set.of("CHECK_ATTEMPT_COUNT", "CHECK_ATTEMPT_SUCCESS_THRESHOLD", "CHECK_DICE_SUM")
                    .contains(mode == null ? "" : mode);
            for (String key : keys) {
                boolean tried = checks.containsKey(key);
                boolean successful = Boolean.TRUE.equals(checks.get(key));
                String[] parts = key.split("@", 2);
                String text = (parts.length == 2 ? "在" + place(parts[1]) : "")
                        + ChineseTextMapper.attributeText(parts[0]) + (attempts ? "判定已尝试" : "判定成功");
                // 骰点累计模式的旧记录写入固定成功标记，只能证明尝试，不能证明判定成功。
                Boolean successEvidence = "CHECK_DICE_SUM".equals(mode) ? null : tried ? successful : null;
                goals.add(new QuestObjectiveVO((attempts ? "ATTEMPT_" : "SUCCESS_") + key, text,
                        attempts ? tried : successful, (attempts ? tried : successful) ? 1 : 0,
                        1, "次", successEvidence, true));
            }
            if ("CHECK_ATTEMPT_SUCCESS_THRESHOLD".equals(mode)) {
                int successCount = (int) keys.stream().filter(k -> Boolean.TRUE.equals(checks.get(k))).count();
                goals.add(goal("SUCCESS_COUNT", "判定成功至少" + target + "项", successCount, target, "项"));
            } else if (keys.isEmpty() || Set.of("CHECK_DICE_SUM", "CHECK_FINAL_VALUE_SUM", "RESOURCE_AMOUNT_SUM")
                    .contains(mode == null ? "" : mode)) {
                String text = actionText(config, target);
                String unit = unit(mode);
                goals.add(goal("TOTAL", text, current, target, unit));
            }
            if ("OFFICIAL_QUEST_002".equals(code) && !hasText(config.getRequiredHistoryCellTag())) {
                notes.add("当前配置只能证明持有乐器时到达无尽之森，不能证明从小马谷出发的路线；不虚构额外路线目标。");
            }
            if ("CHECK_DICE_SUM".equals(mode) && !keys.isEmpty()) {
                notes.add("逐项只勾选已尝试；旧判定进度记录不提供可靠的逐项成功结果。");
            }
        }
        return new QuestObjectivePresentation(goals, conditions, notes.isEmpty() ? "READY" : "PARTIAL", notes);
    }

    public PlayerQuest requireOwnedQuest(Long gameId, Long playerId, Long playerQuestId) {
        PlayerQuest quest = evidenceMapper.selectOwnedQuest(gameId, playerId, playerQuestId);
        if (quest == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "任务归属或任务记录不存在：" + playerQuestId);
        }
        return quest;
    }

    public List<QuestPresentationMapper.QuestState> captureStates(Long gameId, Long playerId) {
        return evidenceMapper.selectQuestStates(gameId, playerId);
    }

    public QuestUpdateVO snapshot(PlayerQuest quest) {
        QuestConfig config = configMapper.selectById(quest.getQuestId());
        if (config == null) throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "任务配置不存在");
        // 快照不是奖励凭据，不重算或补发任何奖励。
        QuestUpdateVO snapshot = new QuestUpdateVO(quest.getId(), quest.getQuestId(), config.getQuestName(), quest.getProgress(),
                config.getTargetCount(), quest.getStatus(), 0, 0);
        snapshot.markStateSnapshot();
        return snapshot;
    }

    private QuestPresentationMapper.EventEvidence requirePilotEvidence(PlayerQuest quest, QuestConfig config) {
        String code = config.getQuestCode();
        String event = "OFFICIAL_QUEST_050".equals(code) ? "WORK_RESOLVED"
                : "OFFICIAL_QUEST_023".equals(code) ? "QUEST_ITEM_SUBMITTED" : "COINS_SPENT";
        String tag = "OFFICIAL_QUEST_050".equals(code) ? "WEATHER_FACTORY"
                : "OFFICIAL_QUEST_023".equals(code) ? "STATION" : "CRYSTAL_MARKET";
        String type = "OFFICIAL_QUEST_050".equals(code) ? null
                : "OFFICIAL_QUEST_023".equals(code) ? "ITEM_CATEGORY" : "SHOP_ITEM";
        int count = "OFFICIAL_QUEST_052".equals(code) ? 5 : 1;
        List<QuestPresentationMapper.EventEvidence> rows;
        try {
            rows = evidenceMapper.selectEventObjectives(quest.getId(), config.getId());
        } catch (BadSqlGrammarException exception) {
            throw new BusinessException(ErrorCode.QUEST_EVENT_CONFIG_MISSING,
                    code + " 无法读取事件目标，请核对既有事件框架表结构与迁移");
        }
        if (rows.size() != 1) {
            throw new BusinessException(ErrorCode.QUEST_EVENT_CONFIG_MISSING, code + " 的展示目标配置数量不正确");
        }
        var row = rows.get(0);
        if (!Objects.equals(row.objectiveNo(), 1) || !event.equals(row.eventType())
                || !"SUCCESS".equals(row.resultType()) || !tag.equals(row.cellTag())
                || !Objects.equals(type, row.objectType())
                || !Objects.equals("OFFICIAL_QUEST_023".equals(code) ? "FOOD" : null, row.objectCode())
                || !Objects.equals(row.targetCount(), count)) {
            throw new BusinessException(ErrorCode.QUEST_EVENT_CONFIG_MISSING, code + " 的展示目标配置不正确");
        }
        return row;
    }

    private List<QuestConditionVO> conditions(Long gameId, GamePlayer player, QuestConfig config) {
        if (player == null || !gameId.equals(player.getGameId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "任务玩家不存在");
        }
        List<QuestConditionVO> result = new ArrayList<>();
        MapCell cell = cellMapper.selectById(player.getCurrentCellId());
        if (hasText(config.getRequiredCellTag())) {
            result.add(new QuestConditionVO("CURRENT_LOCATION", "当前位于" + place(config.getRequiredCellTag()),
                    cell != null && keys(cell.getInteractionTags()).contains(config.getRequiredCellTag().toUpperCase(Locale.ROOT))));
        }
        if (config.getRequiredCellId() != null) {
            result.add(new QuestConditionVO("CURRENT_CELL", "当前位于指定任务格子", config.getRequiredCellId().equals(player.getCurrentCellId())));
        }
        if (hasText(config.getRequiredHistoryCellTag())) {
            result.add(new QuestConditionVO("HISTORY_LOCATION", "曾到达" + place(config.getRequiredHistoryCellTag()),
                    historyService.hasArrivedCellWithTag(gameId, player.getId(), config.getRequiredHistoryCellTag())));
        }
        if (config.getRequiredItemId() != null || hasText(config.getRequiredItemCategory())) {
            QuestConfig isolated = new QuestConfig();
            isolated.setRequiredItemId(config.getRequiredItemId());
            isolated.setRequiredItemCategory(config.getRequiredItemCategory());
            result.add(condition("HELD_ITEM", hasText(config.getRequiredItemCategory())
                    ? "当前持有" + config.getRequiredItemCategory() + "类道具" : "当前持有任务指定道具", player, isolated));
        }
        if (hasText(config.getRequiredPartnerMode())) {
            QuestConfig isolated = new QuestConfig();
            isolated.setRequiredPartnerMode(config.getRequiredPartnerMode());
            result.add(condition("PARTNER_REQUIREMENT", "NONE".equals(config.getRequiredPartnerMode())
                    ? "当前不携带有效伙伴" : "当前携带有效伙伴", player, isolated));
        }
        if (hasText(config.getRequiredAttributeType()) && config.getRequiredAttributeValue() != null) {
            QuestConfig isolated = new QuestConfig();
            isolated.setRequiredAttributeType(config.getRequiredAttributeType());
            isolated.setRequiredAttributeValue(config.getRequiredAttributeValue());
            result.add(condition("TEAM_ATTRIBUTE", "团队" + ChineseTextMapper.attributeText(config.getRequiredAttributeType())
                    + "至少" + config.getRequiredAttributeValue(), player, isolated));
        }
        if (hasText(config.getRequiredPlayerRelation())) {
            QuestConfig isolated = new QuestConfig();
            isolated.setRequiredPlayerRelation(config.getRequiredPlayerRelation());
            result.add(condition("PLAYER_RELATION", relationText(config.getRequiredPlayerRelation()), player, isolated));
        }
        var check = conditionChecker.checkQuest(player, config, player.getCurrentSocialPoints());
        result.add(new QuestConditionVO("EXECUTION_REQUIREMENTS", "满足当前地点、持有物与团队等任务执行条件（不代表轮到自己或行动可用）", check.isPassed()));
        return result;
    }

    private QuestConditionVO condition(String key, String text, GamePlayer player, QuestConfig config) {
        return new QuestConditionVO(key, text, conditionChecker.checkQuest(player, config, player.getCurrentSocialPoints()).isPassed());
    }

    private String relationText(String relation) {
        return switch (relation) {
            case "SAME_CELL_WITH_HIGHEST_EQUIVALENT_PRESTIGE" -> "与折合声望最高的玩家同格";
            case "LOWEST_EQUIVALENT_PRESTIGE_WITH_ANY_OVER_10" -> "自己的折合声望最低且场上有玩家折合声望大于10";
            case "COINS_AT_LEAST_10" -> "当前持有至少10金币";
            case "ACTIVE_ALICORN_PARTNERS_AT_LEAST_3" -> "当前拥有至少三个有效天角兽伙伴";
            case "OWNED_PARTNERS_AT_LEAST_6_AND_EQUIV_GT_20" -> "当前拥有至少六个伙伴且折合声望大于20";
            case "ACTIVE_MAGIC_PANEL_SUM_WITH_PLUS_2_AT_LEAST_18" -> "有效伙伴魔法面板总和（含任务加成）至少18";
            default -> "满足配置的玩家关系条件（" + relation + "）";
        };
    }

    private int effectiveTarget(Long gameId, GamePlayer player, QuestConfig config) {
        int target = integer(config.getTargetCount());
        if (hasText(config.getTargetCountDiscountAttributeType())
                && config.getTargetCountDiscountBelowValue() != null && config.getTargetCountDiscountValue() != null) {
            String attribute = config.getTargetCountDiscountAttributeType();
            int value = "MIND".equals(attribute)
                    ? teamAttributeService.resolveLowestMind(gameId, player.getId(), player.getInitialCharacterId())
                    : teamAttributeService.resolveBestAttribute(gameId, player.getId(), player.getInitialCharacterId(), attribute);
            if (value < config.getTargetCountDiscountBelowValue()) {
                return Math.max(1, target - config.getTargetCountDiscountValue());
            }
        }
        return target;
    }

    private String actionText(QuestConfig config, int target) {
        String prefix = hasText(config.getRequiredCellTag()) ? "在" + place(config.getRequiredCellTag()) + "，" : "";
        String mode = config.getProgressMode();
        if ("CHECK_DICE_SUM".equals(mode)) return prefix + "累计有效骰点达到" + target + "点";
        if ("CHECK_FINAL_VALUE_SUM".equals(mode)) return prefix + "累计判定最终值达到" + target + "点";
        if ("RESOURCE_AMOUNT_SUM".equals(mode)) return prefix + "实际消费累计达到" + target + "金币";
        if ("MOVE_STEP_COUNT".equals(mode)) return "移动累计达到" + target + "格（以原结算规则的有效目标量为准）";
        String action = ACTION_TEXT.get(config.getTriggerType());
        if ("SUBMIT_ITEM".equals(config.getTriggerType())) {
            action = "提交" + (hasText(config.getRequiredItemCategory()) ? config.getRequiredItemCategory() : "符合任务配置的道具");
        }
        if ("TREASURE_STATE_CHECK".equals(config.getTriggerType()) && hasText(config.getRequiredPlayerRelation())) {
            action = relationText(config.getRequiredPlayerRelation()) + "并完成任务结算";
        }
        if ("OFFICIAL_QUEST_064".equals(config.getQuestCode())) action = "移动后与折合声望最高的玩家同格";
        if ("OFFICIAL_QUEST_028".equals(config.getQuestCode())) action = "用声望换取金币";
        if ("OFFICIAL_QUEST_029".equals(config.getQuestCode())) action = "用金币换取声望";
        if ("SOCIAL_CHECK".equals(config.getTriggerType()) || "FULL_SOCIAL_CHECK".equals(config.getTriggerType())) {
            String attribute = !hasText(config.getCheckAttributeTypes()) || keys(config.getCheckAttributeTypes()).contains("RANDOM")
                    ? "规则指定属性" : ChineseTextMapper.attributeListText(config.getCheckAttributeTypes());
            action = attribute + "判定成功";
            if (config.getDifficultyLevel() != null) action += "（难度" + config.getDifficultyLevel() + "）";
            if (config.getRequiredCheckFinalValue() != null) action += "且最终值等于" + config.getRequiredCheckFinalValue();
        }
        return prefix + action + "，累计" + target + "次";
    }

    private QuestObjectiveVO goal(String key, String text, int current, int required, String unit) {
        return new QuestObjectiveVO(key, text, current >= required && required > 0, current, required, unit, null, true);
    }

    private String unit(String mode) {
        if ("CHECK_DICE_SUM".equals(mode) || "CHECK_FINAL_VALUE_SUM".equals(mode)) return "点";
        if ("RESOURCE_AMOUNT_SUM".equals(mode)) return "金币";
        if ("MOVE_STEP_COUNT".equals(mode)) return "格";
        return "次";
    }

    private String place(String tag) { return PLACE_TEXT.getOrDefault(tag, "配置地点（" + tag + "）"); }
    private int integer(Integer value) { return value == null ? 0 : value; }
    private boolean hasText(String text) { return text != null && !text.isBlank(); }
    private List<String> keys(String value) {
        if (!hasText(value)) return List.of();
        return Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .map(s -> s.toUpperCase(Locale.ROOT)).distinct().toList();
    }
}
