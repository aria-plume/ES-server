package com.ariaplume.es.common.localization;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.game.constant.GameConstants;

import java.util.Map;

public final class ChineseTextMapper {

    private static final Map<String, String> ACTION_TEXTS = Map.ofEntries(
            Map.entry(GameConstants.ACTION_TYPE_MOVE_ONE_STEP, "移动"),
            Map.entry(GameConstants.ACTION_TYPE_USE_RAILWAY, "使用铁路"),
            Map.entry(GameConstants.ACTION_TYPE_END_TURN, "结束回合"),
            Map.entry(GameConstants.ACTION_TYPE_WORK, "打工"),
            Map.entry(GameConstants.ACTION_TYPE_SHOP_BUY_ITEM, "购买商店道具"),
            Map.entry(GameConstants.ACTION_TYPE_SHOP_BUY_RESERVED_ITEM, "购买预留道具"),
            Map.entry(GameConstants.ACTION_TYPE_SHOP_SELL_ITEM, "出售道具"),
            Map.entry(GameConstants.ACTION_TYPE_SHOP_REFRESH, "刷新商店"),
            Map.entry(GameConstants.ACTION_TYPE_PLAY_ITEM, "打出道具"),
            Map.entry(GameConstants.ACTION_TYPE_EQUIP_ITEM, "装备道具"),
            Map.entry(GameConstants.ACTION_TYPE_USE_ITEM, "使用道具"),
            Map.entry(GameConstants.ACTION_TYPE_UNEQUIP_ITEM, "收回装备"),
            Map.entry(GameConstants.ACTION_TYPE_DISCARD_ITEM, "弃置道具"),
            Map.entry(GameConstants.ACTION_TYPE_STEAL, "偷窃"),
            Map.entry(GameConstants.ACTION_TYPE_DRAW_PARTNER_OFFER, "翻开伙伴候选"),
            Map.entry(GameConstants.ACTION_TYPE_RECRUIT_PARTNER_FROM_OFFER, "从候选中招募伙伴"),
            Map.entry(GameConstants.ACTION_TYPE_RECRUIT_PARTNER, "招募伙伴"),
            Map.entry("DISMISS_PARTNER", "遣散伙伴"),
            Map.entry(GameConstants.ACTION_TYPE_USE_PARTNER_SKILL, "使用伙伴技能"),
            Map.entry(GameConstants.ACTION_TYPE_USE_CHARACTER_SKILL, "使用角色技能"),
            Map.entry(GameConstants.ACTION_TYPE_ACCEPT_QUEST, "接取任务"),
            Map.entry(GameConstants.ACTION_TYPE_REFRESH_QUEST_OFFERS, "刷新公共任务"),
            Map.entry(GameConstants.ACTION_TYPE_QUEST_FULL_SOCIAL_CHECK, "满社交任务判定"),
            Map.entry(GameConstants.ACTION_TYPE_QUEST_SOCIAL_CHECK, "任务判定"),
            Map.entry(GameConstants.ACTION_TYPE_SUBMIT_QUEST_ITEM, "提交任务道具"),
            Map.entry(GameConstants.ACTION_TYPE_PAY_QUEST_RESOURCE, "支付任务资源"),
            Map.entry(GameConstants.ACTION_TYPE_QUEST_EXCHANGE, "任务交换"),
            Map.entry(GameConstants.ACTION_TYPE_QUEST_DUEL, "任务决斗"),
            Map.entry(GameConstants.ACTION_TYPE_QUEST_RELEASE_BOSS, "释放Boss"),
            Map.entry(GameConstants.ACTION_TYPE_ABANDON_QUEST, "放弃任务"),
            Map.entry("SUBMIT_QUEST", "提交任务结算"),
            Map.entry(GameConstants.ACTION_TYPE_QUEST_COMPLETED, "完成任务"),
            Map.entry(GameConstants.ACTION_TYPE_RESOURCE_EXCHANGE, "资源交换"),
            Map.entry(GameConstants.ACTION_TYPE_INVESTIGATE, "调查"),
            Map.entry(GameConstants.ACTION_TYPE_RESOLVE_INVESTIGATION_CARD, "结算调查卡"),
            Map.entry(GameConstants.ACTION_TYPE_SUBMIT_BOSS_PROGRESS, "推进Boss任务"),
            Map.entry(GameConstants.ACTION_TYPE_USE_BOSS_SKILL, "使用Boss技能"),
            Map.entry(GameConstants.ACTION_TYPE_CLAIM_SOMBRA_CRYSTAL_HEART, "领取水晶之心"),
            Map.entry(GameConstants.ACTION_TYPE_SET_CHRYSALIS_INFILTRATION, "设置虫茧渗透目标"),
            Map.entry(GameConstants.ACTION_TYPE_CHRYSALIS_SWAP_ROYAL_PARTNER, "交换皇家伙伴"),
            Map.entry(GameConstants.ACTION_TYPE_RESOLVE_BOSS_PENDING_EFFECT, "处理Boss待决效果"),
            Map.entry(GameConstants.ACTION_TYPE_RESOLVE_TURN_START_EFFECT, "处理回合开始效果"),
            Map.entry(GameConstants.ACTION_TYPE_GAME_FINISHED, "游戏结算")
    );

    private static final Map<String, String> RESULT_TEXTS = Map.ofEntries(
            Map.entry(GameConstants.RESULT_TYPE_NORMAL_MOVE, "移动成功"),
            Map.entry(GameConstants.RESULT_TYPE_USE_RAILWAY, "铁路移动成功"),
            Map.entry(GameConstants.RESULT_TYPE_END_TURN, "回合已结束"),
            Map.entry(GameConstants.RESULT_TYPE_SHOP_BUY_ITEM, "购买成功"),
            Map.entry(GameConstants.RESULT_TYPE_SHOP_BUY_RESERVED_ITEM, "购买预留道具成功"),
            Map.entry(GameConstants.RESULT_TYPE_SHOP_SELL_ITEM, "出售成功"),
            Map.entry(GameConstants.RESULT_TYPE_SHOP_REFRESH, "刷新成功"),
            Map.entry(GameConstants.RESULT_TYPE_PLAY_ITEM, "道具已打出"),
            Map.entry(GameConstants.RESULT_TYPE_EQUIP_ITEM, "装备成功"),
            Map.entry(GameConstants.RESULT_TYPE_USE_ITEM, "道具已使用"),
            Map.entry(GameConstants.RESULT_TYPE_UNEQUIP_ITEM, "装备已收回"),
            Map.entry(GameConstants.RESULT_TYPE_DISCARD_ITEM, "道具已弃置"),
            Map.entry(GameConstants.RESULT_TYPE_STEAL_SUCCESS, "偷窃成功"),
            Map.entry(GameConstants.RESULT_TYPE_STEAL_FAIL, "偷窃失败"),
            Map.entry(GameConstants.RESULT_TYPE_DRAW_PARTNER_OFFER, "伙伴候选已翻开"),
            Map.entry(GameConstants.RESULT_TYPE_RECRUIT_PARTNER_FROM_OFFER, "伙伴招募成功"),
            Map.entry(GameConstants.RESULT_TYPE_RECRUIT_PARTNER, "伙伴招募成功"),
            Map.entry("DISMISS_PARTNER", "伙伴已遣散"),
            Map.entry(GameConstants.RESULT_TYPE_USE_PARTNER_SKILL, "伙伴技能已生效"),
            Map.entry(GameConstants.RESULT_TYPE_USE_CHARACTER_SKILL, "角色技能已生效"),
            Map.entry(GameConstants.RESULT_TYPE_ACCEPT_QUEST, "任务已接取"),
            Map.entry("SUBMIT_QUEST", "任务已提交结算"),
            Map.entry(GameConstants.RESULT_TYPE_REFRESH_QUEST_OFFERS, "公共任务已刷新"),
            Map.entry(GameConstants.RESULT_TYPE_SUBMIT_QUEST_ITEM, "任务道具已提交"),
            Map.entry(GameConstants.RESULT_TYPE_PAY_QUEST_RESOURCE, "任务资源已支付"),
            Map.entry(GameConstants.RESULT_TYPE_QUEST_EXCHANGE, "任务交换完成"),
            Map.entry(GameConstants.RESULT_TYPE_QUEST_DUEL_SUCCESS, "任务决斗成功"),
            Map.entry(GameConstants.RESULT_TYPE_QUEST_DUEL_FAIL, "任务决斗失败"),
            Map.entry(GameConstants.RESULT_TYPE_QUEST_RELEASE_BOSS, "Boss已释放"),
            Map.entry(GameConstants.RESULT_TYPE_RESOURCE_EXCHANGE, "资源交换完成"),
            Map.entry(GameConstants.RESULT_TYPE_INVESTIGATION_CARD_RESOLVED, "调查卡已结算"),
            Map.entry(GameConstants.RESULT_TYPE_INVESTIGATION_CARD_PENDING, "调查卡等待选择"),
            Map.entry(GameConstants.RESULT_TYPE_BOSS_PROGRESS_SUCCESS, "Boss任务推进成功"),
            Map.entry(GameConstants.RESULT_TYPE_BOSS_PROGRESS_FAIL, "Boss任务推进失败"),
            Map.entry(GameConstants.RESULT_TYPE_BOSS_DEFEATED, "Boss已击败"),
            Map.entry(GameConstants.RESULT_TYPE_USE_BOSS_SKILL, "Boss技能已生效"),
            Map.entry(GameConstants.RESULT_TYPE_CLAIM_SOMBRA_CRYSTAL_HEART, "水晶之心已领取"),
            Map.entry(GameConstants.RESULT_TYPE_SET_CHRYSALIS_INFILTRATION, "虫茧渗透目标已设置"),
            Map.entry(GameConstants.RESULT_TYPE_CHRYSALIS_SWAP_ROYAL_PARTNER, "皇家伙伴已交换"),
            Map.entry(GameConstants.RESULT_TYPE_BOSS_PENDING_EFFECT_RESOLVED, "Boss待决效果已处理"),
            Map.entry(GameConstants.RESULT_TYPE_TURN_START_EFFECT_EXECUTED, "回合开始效果已执行"),
            Map.entry(GameConstants.RESULT_TYPE_TURN_START_EFFECT_SKIPPED, "回合开始效果已跳过")
    );

    private static final Map<String, String> STATUS_TEXTS = Map.ofEntries(
            Map.entry("WAITING", "等待中"),
            Map.entry("CHARACTER_SELECTING", "角色选择中"),
            Map.entry("IN_GAME", "游戏中"),
            Map.entry("RUNNING", "游戏中"),
            Map.entry("FINISHED", "已结束"),
            Map.entry("READY", "已准备"),
            Map.entry("NOT_READY", "未准备"),
            Map.entry("ACTIVE", "生效中"),
            Map.entry("INACTIVE", "未生效"),
            Map.entry("PENDING_ACTIVE", "下回合生效"),
            Map.entry("OPEN", "可选择"),
            Map.entry("CLOSED", "已关闭"),
            Map.entry("COMPLETED", "已完成"),
            Map.entry("READY_TO_SETTLE", "目标已达成，等待回合结束结算"),
            Map.entry("READY_TO_SUBMIT", "目标已达成，等待主动提交"),
            Map.entry("FAILED", "失败"),
            Map.entry("IMPLEMENTED", "已实现"),
            Map.entry("TODO", "待实现"),
            Map.entry("BLOCKED", "受阻")
    );

    private static final Map<String, String> ATTRIBUTE_TEXTS = Map.ofEntries(
            Map.entry("STRENGTH", "力量"),
            Map.entry("SPEED", "速度"),
            Map.entry("SOCIAL", "社交"),
            Map.entry("MAGIC", "魔法"),
            Map.entry("CHARM", "魅力"),
            Map.entry("MIND", "心灵")
    );

    private static final Map<String, String> ITEM_TYPE_TEXTS = Map.ofEntries(
            Map.entry("EQUIPMENT", "装备"),
            Map.entry("CONSUMABLE", "消耗品"),
            Map.entry("SKILL", "技能道具")
    );

    private static final Map<String, String> LOCATION_TEXTS = Map.ofEntries(
            Map.entry("HAND", "手牌"),
            Map.entry("EQUIPPED", "装备栏"),
            Map.entry("DISCARDED", "弃牌堆"),
            Map.entry("SHOP", "商店"),
            Map.entry("DECK", "牌堆"),
            Map.entry("RESERVED", "预留区")
    );

    private static final Map<String, String> REASON_TEXTS = Map.ofEntries(
            Map.entry("game is not running", "游戏尚未开始"),
            Map.entry("game is finished", "游戏已经结束"),
            Map.entry("not current turn", "还没轮到你"),
            Map.entry("not enough speed points", "速度点不足"),
            Map.entry("current cell is not a work cell", "当前格子不能打工"),
            Map.entry("not enough social points", "社交点不足"),
            Map.entry("current cell is not a partner summon cell", "当前格子不能招募伙伴"),
            Map.entry("no available partner active skill", "当前没有可用的伙伴主动技能"),
            Map.entry("current cell is not an exchange cell", "当前格子不能进行资源交换"),
            Map.entry("not enough exchange resources", "可交换资源不足"),
            Map.entry("no open partner offer", "当前没有打开的伙伴候选"),
            Map.entry("no pending turn start effect", "没有待处理的回合开始效果"),
            Map.entry("pending turn start effect", "需要先处理回合开始效果"),
            Map.entry("no pending boss effect", "没有待处理的Boss效果"),
            Map.entry("pending boss effect", "需要先处理Boss待决效果"),
            Map.entry("boss skill unavailable", "当前不能使用Boss技能"),
            Map.entry("crystal heart unavailable", "当前不能领取水晶之心"),
            Map.entry("chrysalis infiltration unavailable", "当前不能设置虫茧渗透"),
            Map.entry("chrysalis royal partner swap unavailable", "当前不能交换皇家伙伴")
    );

    private static final Map<String, String> SOURCE_TYPE_TEXTS = Map.ofEntries(
            Map.entry("WORK", "打工"),
            Map.entry("QUEST", "任务"),
            Map.entry("STEAL", "偷窃"),
            Map.entry("INVESTIGATION", "调查"),
            Map.entry("BOSS", "Boss"),
            Map.entry("PARTNER", "伙伴"),
            Map.entry("ITEM", "道具"),
            Map.entry("MOVEMENT", "移动")
    );

    private static final Map<String, String> PARTNER_TYPE_TEXTS = Map.ofEntries(
            Map.entry("NORMAL", "普通伙伴"),
            Map.entry("VILLAIN", "反派伙伴"),
            Map.entry("BOSS", "Boss伙伴"),
            Map.entry("ALICORN", "天角兽伙伴")
    );

    private static final Map<String, String> TRIGGER_TYPE_TEXTS = Map.ofEntries(
            Map.entry("ON_ACCEPT", "接取时触发"),
            Map.entry("ON_ARRIVE", "到达地点触发"),
            Map.entry("ON_CHECK", "判定触发"),
            Map.entry("ON_FULL_SOCIAL_CHECK", "满社交判定触发"),
            Map.entry("ON_SUBMIT_ITEM", "提交道具触发"),
            Map.entry("ON_PAY_RESOURCE", "支付资源触发"),
            Map.entry("ON_EXCHANGE", "交换触发"),
            Map.entry("ON_DUEL", "决斗触发"),
            Map.entry("ON_BOSS_RELEASE", "释放Boss触发")
    );

    private static final Map<String, String> PROGRESS_MODE_TEXTS = Map.ofEntries(
            Map.entry("NONE", "无进度"),
            Map.entry("COUNT", "累计次数"),
            Map.entry("CHECK_ATTEMPT_COUNT", "累计判定次数"),
            Map.entry("CHECK_SUCCESS_COUNT", "累计成功次数"),
            Map.entry("ITEM_SUBMIT_COUNT", "累计提交道具"),
            Map.entry("RESOURCE_PAY_COUNT", "累计支付资源")
    );

    private static final Map<String, String> MEMBER_ROLE_TEXTS = Map.ofEntries(
            Map.entry("OWNER", "房主"),
            Map.entry("MEMBER", "成员")
    );

    private static final Map<String, String> EDGE_TYPE_TEXTS = Map.ofEntries(
            Map.entry("NORMAL", "普通道路"),
            Map.entry("RAILWAY", "铁路"),
            Map.entry("STATION_ROUTE", "铁路"),
            Map.entry("EVERFREE", "无尽之森道路"),
            Map.entry("GAP", "板块缝隙"),
            Map.entry("BLOCKED", "不可通行道路")
    );

    private static final Map<String, String> REQUIRED_ABILITY_TEXTS = Map.ofEntries(
            Map.entry("EVERFREE_IMMUNITY", "无尽之森通行能力"),
            Map.entry("EVERFREE", "无尽之森通行能力"),
            Map.entry("GAP_JUMP", "跨越缝隙能力"),
            Map.entry("FLY", "飞行能力"),
            Map.entry("RAILWAY", "铁路通行能力")
    );

    private static final Map<String, String> INVESTIGATION_CARD_TYPE_TEXTS = Map.ofEntries(
            Map.entry("ITEM", "调查道具"),
            Map.entry("QUEST", "调查任务"),
            Map.entry("PARTNER", "调查伙伴"),
            Map.entry("BOSS", "反派调查")
    );

    private static final Map<String, String> TARGET_TYPE_TEXTS = Map.ofEntries(
            Map.entry("ITEM", "道具"),
            Map.entry("QUEST", "任务"),
            Map.entry("PARTNER", "伙伴"),
            Map.entry("BOSS", "反派"),
            Map.entry("CELL", "格子"),
            Map.entry("PLAYER", "玩家")
    );

    private static final Map<String, String> ANIMATION_TYPE_TEXTS = Map.ofEntries(
            Map.entry(GameConstants.ANIMATION_TYPE_PLAYER_MOVE, "玩家移动")
    );

    private static final Map<String, String> MAP_CELL_NAME_TEXTS = Map.of();

    private static final Map<String, String> ERROR_MESSAGE_TEXTS = Map.ofEntries(
            Map.entry("not enough social points", "社交点不足"),
            Map.entry("not enough coins", "金币不足"),
            Map.entry("not enough prestige", "声望不足"),
            Map.entry("not enough speed points", "速度点不足"),
            Map.entry("not enough action points", "行动点不足"),
            Map.entry("not enough free load", "剩余负重不足"),
            Map.entry("invalid action", "无效行动"),
            Map.entry("invalid exchange direction", "无效的交换方向"),
            Map.entry("current cell not found", "当前格子不存在"),
            Map.entry("work is not available here", "当前位置不能打工"),
            Map.entry("current cell is not an investigation point", "当前位置不是调查点"),
            Map.entry("no pending investigation card", "没有待处理的调查卡"),
            Map.entry("current cell is not a quest point", "当前位置不是任务点"),
            Map.entry("no accepted quest check can be performed here", "当前位置没有可执行判定的已接任务"),
            Map.entry("social points must be full", "社交点必须为满"),
            Map.entry("quest attribute already completed", "该任务属性目标已经完成"),
            Map.entry("attributeType is not allowed by this quest", "该任务不允许使用这个属性判定"),
            Map.entry("item must be in hand", "道具必须在手牌中"),
            Map.entry("item type is not available for this action", "该道具类型不能执行这个行动"),
            Map.entry("equipment slots are full", "装备栏已满"),
            Map.entry("unsupported item type", "暂不支持该道具类型"),
            Map.entry("player item not found", "玩家道具不存在"),
            Map.entry("item config unavailable", "道具配置不可用"),
            Map.entry("reserved shop item not found", "预留商店道具不存在"),
            Map.entry("partner is not available", "伙伴当前不可招募"),
            Map.entry("partner already recruited", "该伙伴已经被招募"),
            Map.entry("partner deck has no available cards", "伙伴牌堆没有可用卡牌"),
            Map.entry("invalid partner offer card", "无效的伙伴候选卡"),
            Map.entry("invalid partner", "无效伙伴"),
            Map.entry("no recruit condition can be satisfied", "当前不满足任何招募条件"),
            Map.entry("missing required item", "缺少所需道具"),
            Map.entry("partner skill is not implemented", "该伙伴技能暂未实现"),
            Map.entry("partner skill is not available", "该伙伴技能当前不可用"),
            Map.entry("character skill is not implemented", "该角色技能暂未实现"),
            Map.entry("character skill is already prepared", "该角色技能已经准备过"),
            Map.entry("character skill usage limit reached", "该角色技能使用次数已达上限"),
            Map.entry("current cell is not a station", "当前位置不是车站"),
            Map.entry("target cell is not a station", "目标格不是车站"),
            Map.entry("target cell is blocked", "目标格被阻挡"),
            Map.entry("target player cannot be yourself", "目标玩家不能是自己"),
            Map.entry("target is out of range", "目标超出范围"),
            Map.entry("unknown steal target type", "未知的偷窃目标类型"),
            Map.entry("target player unavailable", "目标玩家不可用"),
            Map.entry("target player must be in the same cell", "目标玩家必须与你在同一格"),
            Map.entry("target player is protected from steal", "目标玩家受到保护，不能被偷窃"),
            Map.entry("target player has no coins", "目标玩家没有金币"),
            Map.entry("target player has no stealable item", "目标玩家没有可偷窃的道具"),
            Map.entry("target player has no stealable partner", "目标玩家没有可偷窃的伙伴"),
            Map.entry("target player has no stealable quest", "目标玩家没有可偷窃的任务"),
            Map.entry("no pending turn start effect", "没有待处理的回合开始效果"),
            Map.entry("unsupported turn start effect", "暂不支持该回合开始效果"),
            Map.entry("this turn start effect cannot be skipped", "该回合开始效果不能跳过"),
            Map.entry("no pending boss effect", "没有待处理的Boss效果"),
            Map.entry("unsupported pending boss effect", "暂不支持该Boss待决效果"),
            Map.entry("harmony source is already hidden", "谐律之源已经被隐藏")
    );

    private ChineseTextMapper() {
    }

    public static String actionText(String code) {
        return mapCode(ACTION_TEXTS, code);
    }

    public static String resultText(String code) {
        return mapCode(RESULT_TEXTS, code);
    }

    public static String statusText(String code) {
        return mapCode(STATUS_TEXTS, code);
    }

    public static String questSubmissionReasonText(String code) {
        return switch (code) {
            case "TARGETS_NOT_ACHIEVED" -> "任务目标尚未全部达成";
            case "QUEST_FINALIZED" -> "任务已经结束";
            case "GAME_NOT_RUNNING" -> "对局已经结束";
            case "NOT_OWN_TURN" -> "尚未轮到你";
            case "GAME_PAUSED" -> "对局暂停，等待重连";
            case "NOT_MIDDLE_PHASE" -> "请在回合可行动阶段提交";
            case "PERSONAL_TURN_NOT_REACHED" -> "尚未达到最早可提交的个人回合";
            case "CHECK_ROLL_PENDING" -> "请先完成待掷骰判定";
            case "PENDING_REWARD_BLOCKED" -> "请先处理奖励队首";
            default -> "当前不能提交任务，请刷新状态";
        };
    }

    public static String attributeText(String code) {
        return mapCode(ATTRIBUTE_TEXTS, code);
    }

    public static String itemTypeText(String code) {
        return mapCode(ITEM_TYPE_TEXTS, code);
    }

    public static String locationText(String code) {
        return mapCode(LOCATION_TEXTS, code);
    }

    public static String reasonText(String reason) {
        if (!hasText(reason)) {
            return null;
        }
        String normalized = reason.trim();
        String mapped = REASON_TEXTS.get(normalized);
        if (mapped != null) {
            return mapped;
        }
        return looksLikeChineseText(normalized) ? normalized : "暂时不能执行该行动";
    }

    public static String sourceTypeText(String code) {
        return mapCode(SOURCE_TYPE_TEXTS, code);
    }

    public static String partnerTypeText(String code) {
        return mapCode(PARTNER_TYPE_TEXTS, code);
    }

    public static String triggerTypeText(String code) {
        return mapCode(TRIGGER_TYPE_TEXTS, code);
    }

    public static String progressModeText(String code) {
        return mapCode(PROGRESS_MODE_TEXTS, code);
    }

    public static String memberRoleText(String code) {
        return mapCode(MEMBER_ROLE_TEXTS, code);
    }

    public static String edgeTypeText(String code) {
        return mapCode(EDGE_TYPE_TEXTS, code);
    }

    public static String requiredAbilityText(String code) {
        return mapCode(REQUIRED_ABILITY_TEXTS, code);
    }

    public static String investigationCardTypeText(String code) {
        return mapCode(INVESTIGATION_CARD_TYPE_TEXTS, code);
    }

    public static String targetTypeText(String code) {
        return mapCode(TARGET_TYPE_TEXTS, code);
    }

    public static String animationTypeText(String code) {
        return mapCode(ANIMATION_TYPE_TEXTS, code);
    }

    public static String mapCellNameText(String cellName) {
        return mapCode(MAP_CELL_NAME_TEXTS, cellName);
    }

    public static String attributeListText(String codes) {
        if (!hasText(codes)) {
            return null;
        }
        String[] parts = codes.split(",");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            String text = attributeText(part);
            if (!hasText(text)) {
                continue;
            }
            if (!builder.isEmpty()) {
                builder.append("、");
            }
            builder.append(text);
        }
        return builder.isEmpty() ? null : builder.toString();
    }

    public static String checkResultText(String resultType) {
        if ("SUCCESS".equalsIgnoreCase(trimToNull(resultType))) {
            return "成功";
        }
        if ("FAIL".equalsIgnoreCase(trimToNull(resultType)) || "FAILED".equalsIgnoreCase(trimToNull(resultType))) {
            return "失败";
        }
        return resultText(resultType);
    }

    public static String rawMessageText(String rawMessage) {
        if (!hasText(rawMessage)) {
            return null;
        }
        String message = rawMessage.trim();
        if (looksLikeChineseText(message)) {
            return stripFinalPunctuation(message);
        }
        String lower = message.toLowerCase();
        if ("work succeeded".equals(lower)) {
            return "打工成功";
        }
        if ("work failed".equals(lower)) {
            return "打工失败";
        }
        if ("quest completed".equals(lower)) {
            return "任务完成";
        }
        if ("quest failed".equals(lower)) {
            return "任务失败";
        }
        if ("action completed".equals(lower)) {
            return "行动已完成";
        }
        if (lower.startsWith("resource exchange: spent")) {
            return "资源交换完成";
        }
        if (lower.startsWith("turn start option available:")) {
            return "有一个回合开始效果可处理：" + afterColon(message, "未知效果");
        }
        if (lower.startsWith("skipped turn start effect:")) {
            return "已跳过回合开始效果：" + afterColon(message, "未知效果");
        }
        if (lower.contains("magic becomes action points")) {
            return "回合开始效果生效：魔法值转化为行动点";
        }
        if (lower.contains("spent all action points and moved anywhere")) {
            return "回合开始效果生效：花费所有行动点并移动";
        }
        if (lower.contains("converted") && lower.contains("action point")) {
            return "回合开始效果生效：行动点与负重完成转换";
        }
        if (lower.startsWith("gained treasure quest:")) {
            return "获得宝藏任务：「" + afterColon(message, "未知任务") + "」";
        }
        if (lower.startsWith("submitted item for quest:")) {
            return "已为任务「" + afterColon(message, "当前任务") + "」提交道具";
        }
        if (lower.contains("quest check succeeded")) {
            return "任务判定成功";
        }
        if (lower.contains("quest check failed")) {
            return "任务判定失败";
        }
        if (lower.contains("exchanged")) {
            return "交换完成";
        }
        if (lower.contains("duel attacker final value")) {
            return "任务决斗：进攻方判定值已记录";
        }
        if (lower.contains("duel defender final value")) {
            return "任务决斗：防守方判定值已记录";
        }
        if (lower.contains("duel prestige transferred")) {
            return "任务决斗：声望转移已结算";
        }
        if (lower.contains("could not recruit partner")) {
            return "未能招募伙伴";
        }
        if (lower.contains("recruited partner")) {
            return "招募伙伴成功";
        }
        if (lower.contains("revealed") && lower.contains("partner")) {
            return "已翻开伙伴候选卡";
        }
        if (lower.contains("steal") && lower.contains("success")) {
            return "偷窃成功";
        }
        if (lower.contains("steal") && lower.contains("fail")) {
            return "偷窃失败";
        }
        if (lower.contains("boss") && lower.contains("defeated")) {
            return "Boss已被击败";
        }
        if (lower.contains("dj skill succeeded")) {
            return "DJ技能成功，获得金币";
        }
        if (lower.contains("dj skill failed")) {
            return "DJ技能失败";
        }
        if (lower.contains("octavia skill succeeded")) {
            return "奥塔维亚技能成功，获得声望";
        }
        if (lower.contains("octavia skill failed")) {
            return "奥塔维亚技能失败";
        }
        if (lower.contains("rainbow dash sonic rainboom")) {
            return "云宝技能生效，完成跨越移动";
        }
        if (lower.contains("rarity fashion design failed")) {
            return "珍奇技能判定失败";
        }
        if (lower.contains("rarity fashion design succeeded")) {
            return "珍奇技能判定成功";
        }
        if (lower.contains("apple bloom copied")) {
            return "苹果丽丽复制了一次伙伴技能";
        }
        if (lower.contains("thorax changed form")) {
            return "索瑞斯变形效果已触发，请选择替换伙伴";
        }
        if (lower.contains("thorax option:")) {
            return "索瑞斯可选择一张候选伙伴卡";
        }
        if (lower.contains("trixie escape succeeded")) {
            return "崔克茜逃脱成功，取消惩罚";
        }
        if (lower.contains("trixie escape failed")) {
            return "崔克茜逃脱失败";
        }
        if (lower.contains("sunset shimmer effect")) {
            return "余晖烁烁效果生效，获得声望";
        }
        if (lower.contains("skill")) {
            return "技能已生效";
        }
        return "行动已完成";
    }

    public static String errorMessageText(String message, ErrorCode errorCode) {
        if (!hasText(message)) {
            return errorCode == null ? "操作失败" : errorCode.getDefaultMessage();
        }
        String normalized = stripFinalPunctuation(message.trim());
        if (looksLikeChineseText(normalized)) {
            return normalized;
        }

        String lower = normalized.toLowerCase();
        String exact = ERROR_MESSAGE_TEXTS.get(lower);
        if (exact != null) {
            return exact;
        }

        String patternText = patternErrorMessageText(lower);
        if (patternText != null) {
            return patternText;
        }

        return errorCode == null ? "操作失败，请检查当前行动是否满足条件" : errorCode.getDefaultMessage();
    }

    private static String patternErrorMessageText(String lower) {
        if (lower.endsWith(" is required") || lower.endsWith(" cannot be empty")) {
            return "缺少必要参数";
        }
        if (lower.endsWith(" must be a number") || lower.endsWith(" is invalid") || lower.startsWith("invalid ")) {
            return "参数格式不正确";
        }
        if (lower.contains("must be card, prestige, or coins")) {
            return "奖励选项必须是卡牌、声望或金币";
        }
        if (lower.contains("must be execute or skip")) {
            return "请选择执行或跳过";
        }
        if (lower.contains("must be speed_to_load or load_to_speed")) {
            return "转换方向不正确";
        }
        if (lower.contains("target player cannot be self")) {
            return "目标玩家不能是自己";
        }
        if (lower.contains("target player is not on the same cell")) {
            return "目标玩家不在同一格";
        }
        if (lower.contains("current cell is not")) {
            return "当前位置不能执行该行动";
        }
        if (lower.contains("not available")) {
            return "当前不能执行该行动";
        }
        if (lower.contains("not enough")) {
            return "资源不足";
        }
        if (lower.contains("already used")) {
            return "该效果已经使用过";
        }
        if (lower.contains("already recruited")) {
            return "该伙伴已经被招募";
        }
        return null;
    }

    private static String mapCode(Map<String, String> mappings, String code) {
        String normalized = trimToNull(code);
        if (normalized == null) {
            return null;
        }
        String mapped = mappings.get(normalized);
        if (mapped != null) {
            return mapped;
        }
        return looksLikeChineseText(normalized) ? normalized : normalized;
    }

    private static String trimToNull(String value) {
        if (!hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private static String afterColon(String message, String fallback) {
        int index = message.indexOf(':');
        if (index < 0 || index + 1 >= message.length()) {
            return fallback;
        }
        String value = message.substring(index + 1).trim();
        return hasText(value) ? value : fallback;
    }

    private static String stripFinalPunctuation(String value) {
        String result = value.trim();
        while (result.endsWith("。") || result.endsWith(".") || result.endsWith("！") || result.endsWith("!")) {
            result = result.substring(0, result.length() - 1).trim();
        }
        return result;
    }

    private static boolean looksLikeChineseText(String value) {
        for (int i = 0; i < value.length(); i++) {
            Character.UnicodeScript script = Character.UnicodeScript.of(value.charAt(i));
            if (Character.UnicodeScript.HAN.equals(script)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
