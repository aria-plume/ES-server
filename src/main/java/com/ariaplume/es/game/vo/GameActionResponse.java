package com.ariaplume.es.game.vo;

import java.util.List;

import com.ariaplume.es.boss.vo.BossProgressResultVO;
import com.ariaplume.es.common.localization.ChineseTextMapper;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.investigation.vo.InvestigationResultVO;
import com.ariaplume.es.partner.vo.PartnerRecruitResultVO;
import com.ariaplume.es.partner.vo.PartnerOfferResultVO;
import com.ariaplume.es.shop.vo.ItemSellResultVO;
import com.ariaplume.es.shop.vo.ItemUseResultVO;
import com.ariaplume.es.shop.vo.ShopBuyResultVO;
import com.ariaplume.es.shop.vo.ShopRefreshResultVO;
import com.ariaplume.es.quest.vo.QuestCheckResultVO;
import com.ariaplume.es.work.vo.WorkResultVO;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;

public class GameActionResponse {
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private java.util.Map<String,Object> rewardSettlement;
    public java.util.Map<String,Object> getRewardSettlement(){return rewardSettlement;}
    public void setRewardSettlement(java.util.Map<String,Object> value){rewardSettlement=value;}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private java.util.Map<String,Object> partnerRecruitment;
    public java.util.Map<String,Object> getPartnerRecruitment(){return partnerRecruitment;}
    public void setPartnerRecruitment(java.util.Map<String,Object> value){partnerRecruitment=value;}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private java.util.Map<String,Object> partnerSkill;
    public java.util.Map<String,Object> getPartnerSkill(){return partnerSkill;}
    public void setPartnerSkill(java.util.Map<String,Object> value){partnerSkill=value;}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private java.util.Map<String,Object> theft;
    public java.util.Map<String,Object> getTheft(){return theft;}
    public void setTheft(java.util.Map<String,Object> value){theft=value;}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private java.util.Map<String,Object> characterSkill;
    public java.util.Map<String,Object> getCharacterSkill(){return characterSkill;}
    public void setCharacterSkill(java.util.Map<String,Object> value){characterSkill=value;}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private ResourceExchangeResultVO resourceExchange;
    public ResourceExchangeResultVO getResourceExchange(){return resourceExchange;}
    public void setResourceExchange(ResourceExchangeResultVO value){resourceExchange=value;}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private java.util.Map<String,Object> itemOperation;
    public java.util.Map<String,Object> getItemOperation(){return itemOperation;}
    public void setItemOperation(java.util.Map<String,Object> value){itemOperation=value;}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private com.ariaplume.es.quest.vo.QuestSettlementVO questSettlement;
    public com.ariaplume.es.quest.vo.QuestSettlementVO getQuestSettlement(){return questSettlement;}
    public void setQuestSettlement(com.ariaplume.es.quest.vo.QuestSettlementVO value){questSettlement=value;}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private com.ariaplume.es.partner.vo.PartnerDismissalResultVO partnerDismissal;
    public com.ariaplume.es.partner.vo.PartnerDismissalResultVO getPartnerDismissal(){return partnerDismissal;}
    public void setPartnerDismissal(com.ariaplume.es.partner.vo.PartnerDismissalResultVO value){partnerDismissal=value;}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private List<DeckDrawResultVO> deckDraws;
    public List<DeckDrawResultVO> getDeckDraws(){return deckDraws;}
    public void setDeckDraws(List<DeckDrawResultVO> draws){this.deckDraws=List.copyOf(draws);}
    public void applyEngineDetails(ShopBuyResultVO buy,ShopRefreshResultVO refresh,ItemUseResultVO use,ItemSellResultVO sell,
                                   PartnerOfferResultVO offer,PartnerRecruitResultVO recruit) {
        this.shopBuy=buy;this.shopRefresh=refresh;this.itemUse=use;this.itemSell=sell;this.partnerOffer=offer;this.partnerRecruit=recruit;
        this.playerFacingMessage=buildPlayerFacingMessage();
    }

    public void replaceQuestUpdates(List<QuestUpdateVO> updates) {
        this.questUpdates = updates;
    }

    public void refreshAfterEvents(List<String> logs, PlayerViewResponse view, List<AvailableActionVO> actions) {
        this.logs = logs;
        this.playerFacingLogs = buildPlayerFacingLogs(logs);
        this.playerFacingMessage = buildPlayerFacingMessage();
        this.playerViewState = view;
        this.nextAvailableActions = actions;
    }

    private Long gameId;
    private Long oldStateVersion;
    private Long newStateVersion;
    private String actionType;
    private String actionTypeText;
    private String resultType;
    private String resultTypeText;
    private MovementResultVO movement;
    private WorkResultVO work;
    private ShopBuyResultVO shopBuy;
    private ShopRefreshResultVO shopRefresh;
    private ItemUseResultVO itemUse;
    private ItemSellResultVO itemSell;
    private PartnerOfferResultVO partnerOffer;
    private PartnerRecruitResultVO partnerRecruit;
    private QuestCheckResultVO questCheck;
    private InvestigationResultVO investigation;
    private BossProgressResultVO bossProgress;
    private List<QuestUpdateVO> questUpdates;
    private List<ActionAnimationVO> animations;
    private List<String> logs;
    private List<String> playerFacingLogs;
    private String playerFacingMessage;
    private PlayerViewResponse playerViewState;
    private List<AvailableActionVO> nextAvailableActions;
    private PendingCheckVO pendingCheck;

    // 幂等重试从首次响应 JSON 恢复对象，不再次执行行动。
    public GameActionResponse() {
    }

    public GameActionResponse(Long gameId,
                              Long oldStateVersion,
                              Long newStateVersion,
                              String actionType,
                              String resultType,
                              MovementResultVO movement,
                              WorkResultVO work,
                              ShopBuyResultVO shopBuy,
                              ShopRefreshResultVO shopRefresh,
                              ItemUseResultVO itemUse,
                              ItemSellResultVO itemSell,
                              PartnerRecruitResultVO partnerRecruit,
                              QuestCheckResultVO questCheck,
                              List<QuestUpdateVO> questUpdates,
                              List<ActionAnimationVO> animations,
                              List<String> logs,
                              PlayerViewResponse playerViewState,
                              List<AvailableActionVO> nextAvailableActions) {
        this(gameId,
                oldStateVersion,
                newStateVersion,
                actionType,
                resultType,
                movement,
                work,
                shopBuy,
                shopRefresh,
                itemUse,
                itemSell,
                null,
                partnerRecruit,
                questCheck,
                questUpdates,
                animations,
                logs,
                playerViewState,
                nextAvailableActions);
    }

    public GameActionResponse(Long gameId,
                              Long oldStateVersion,
                              Long newStateVersion,
                              String actionType,
                              String resultType,
                              MovementResultVO movement,
                              WorkResultVO work,
                              ShopBuyResultVO shopBuy,
                              ShopRefreshResultVO shopRefresh,
                              ItemUseResultVO itemUse,
                              ItemSellResultVO itemSell,
                              PartnerOfferResultVO partnerOffer,
                              PartnerRecruitResultVO partnerRecruit,
                              QuestCheckResultVO questCheck,
                              List<QuestUpdateVO> questUpdates,
                              List<ActionAnimationVO> animations,
                              List<String> logs,
                              PlayerViewResponse playerViewState,
                              List<AvailableActionVO> nextAvailableActions) {
        this.gameId = gameId;
        this.oldStateVersion = oldStateVersion;
        this.newStateVersion = newStateVersion;
        this.actionType = actionType;
        this.actionTypeText = ChineseTextMapper.actionText(actionType);
        this.resultType = resultType;
        this.resultTypeText = ChineseTextMapper.resultText(resultType);
        this.movement = movement;
        this.work = work;
        this.shopBuy = shopBuy;
        this.shopRefresh = shopRefresh;
        this.itemUse = itemUse;
        this.itemSell = itemSell;
        this.partnerOffer = partnerOffer;
        this.partnerRecruit = partnerRecruit;
        this.questCheck = questCheck;
        this.investigation = null;
        this.bossProgress = null;
        this.questUpdates = questUpdates;
        this.animations = animations;
        this.logs = logs;
        this.playerFacingLogs = buildPlayerFacingLogs(logs);
        this.playerFacingMessage = buildPlayerFacingMessage();
        this.playerViewState = playerViewState;
        this.nextAvailableActions = nextAvailableActions;
    }

    public GameActionResponse(Long gameId,
                              Long oldStateVersion,
                              Long newStateVersion,
                              String actionType,
                              String resultType,
                              MovementResultVO movement,
                              WorkResultVO work,
                              ShopBuyResultVO shopBuy,
                              ShopRefreshResultVO shopRefresh,
                              ItemUseResultVO itemUse,
                              ItemSellResultVO itemSell,
                              PartnerOfferResultVO partnerOffer,
                              PartnerRecruitResultVO partnerRecruit,
                              QuestCheckResultVO questCheck,
                              InvestigationResultVO investigation,
                              List<QuestUpdateVO> questUpdates,
                              List<ActionAnimationVO> animations,
                              List<String> logs,
                              PlayerViewResponse playerViewState,
                              List<AvailableActionVO> nextAvailableActions) {
        this.gameId = gameId;
        this.oldStateVersion = oldStateVersion;
        this.newStateVersion = newStateVersion;
        this.actionType = actionType;
        this.actionTypeText = ChineseTextMapper.actionText(actionType);
        this.resultType = resultType;
        this.resultTypeText = ChineseTextMapper.resultText(resultType);
        this.movement = movement;
        this.work = work;
        this.shopBuy = shopBuy;
        this.shopRefresh = shopRefresh;
        this.itemUse = itemUse;
        this.itemSell = itemSell;
        this.partnerOffer = partnerOffer;
        this.partnerRecruit = partnerRecruit;
        this.questCheck = questCheck;
        this.investigation = investigation;
        this.bossProgress = null;
        this.questUpdates = questUpdates;
        this.animations = animations;
        this.logs = logs;
        this.playerFacingLogs = buildPlayerFacingLogs(logs);
        this.playerFacingMessage = buildPlayerFacingMessage();
        this.playerViewState = playerViewState;
        this.nextAvailableActions = nextAvailableActions;
    }

    public GameActionResponse(Long gameId,
                              Long oldStateVersion,
                              Long newStateVersion,
                              String actionType,
                              String resultType,
                              MovementResultVO movement,
                              WorkResultVO work,
                              ShopBuyResultVO shopBuy,
                              ShopRefreshResultVO shopRefresh,
                              ItemUseResultVO itemUse,
                              ItemSellResultVO itemSell,
                              PartnerOfferResultVO partnerOffer,
                              PartnerRecruitResultVO partnerRecruit,
                              QuestCheckResultVO questCheck,
                              InvestigationResultVO investigation,
                              BossProgressResultVO bossProgress,
                              List<QuestUpdateVO> questUpdates,
                              List<ActionAnimationVO> animations,
                              List<String> logs,
                              PlayerViewResponse playerViewState,
                              List<AvailableActionVO> nextAvailableActions) {
        this.gameId = gameId;
        this.oldStateVersion = oldStateVersion;
        this.newStateVersion = newStateVersion;
        this.actionType = actionType;
        this.actionTypeText = ChineseTextMapper.actionText(actionType);
        this.resultType = resultType;
        this.resultTypeText = ChineseTextMapper.resultText(resultType);
        this.movement = movement;
        this.work = work;
        this.shopBuy = shopBuy;
        this.shopRefresh = shopRefresh;
        this.itemUse = itemUse;
        this.itemSell = itemSell;
        this.partnerOffer = partnerOffer;
        this.partnerRecruit = partnerRecruit;
        this.questCheck = questCheck;
        this.investigation = investigation;
        this.bossProgress = bossProgress;
        this.questUpdates = questUpdates;
        this.animations = animations;
        this.logs = logs;
        this.playerFacingLogs = buildPlayerFacingLogs(logs);
        this.playerFacingMessage = buildPlayerFacingMessage();
        this.playerViewState = playerViewState;
        this.nextAvailableActions = nextAvailableActions;
    }

    public Long getGameId() {
        return gameId;
    }

    public Long getOldStateVersion() {
        return oldStateVersion;
    }

    public Long getNewStateVersion() {
        return newStateVersion;
    }

    public String getActionType() {
        return actionType;
    }

    public String getActionTypeText() {
        return actionTypeText;
    }

    public String getResultType() {
        return resultType;
    }

    public String getResultTypeText() {
        return resultTypeText;
    }

    public MovementResultVO getMovement() {
        return movement;
    }

    public WorkResultVO getWork() {
        return work;
    }

    public ShopBuyResultVO getShopBuy() {
        return shopBuy;
    }

    public ShopRefreshResultVO getShopRefresh() {
        return shopRefresh;
    }

    public ItemUseResultVO getItemUse() {
        return itemUse;
    }

    public ItemSellResultVO getItemSell() {
        return itemSell;
    }

    public PartnerOfferResultVO getPartnerOffer() {
        return partnerOffer;
    }

    public PartnerRecruitResultVO getPartnerRecruit() {
        return partnerRecruit;
    }

    public QuestCheckResultVO getQuestCheck() {
        return questCheck;
    }

    public InvestigationResultVO getInvestigation() {
        return investigation;
    }

    public BossProgressResultVO getBossProgress() {
        return bossProgress;
    }

    public List<QuestUpdateVO> getQuestUpdates() {
        return questUpdates;
    }

    public List<ActionAnimationVO> getAnimations() {
        return animations;
    }

    public List<String> getLogs() {
        return logs;
    }

    public List<String> getPlayerFacingLogs() {
        return playerFacingLogs;
    }

    public String getPlayerFacingMessage() {
        return playerFacingMessage;
    }

    public void setPlayerFacingMessage(String message) { this.playerFacingMessage=message; }

    public PlayerViewResponse getPlayerViewState() {
        return playerViewState;
    }

    public List<AvailableActionVO> getNextAvailableActions() {
        return nextAvailableActions;
    }

    public PendingCheckVO getPendingCheck() {
        return pendingCheck;
    }

    public void setPendingCheck(PendingCheckVO pendingCheck) {
        this.pendingCheck = pendingCheck;
        if(pendingCheck!=null && "WAITING_ROLL".equals(pendingCheck.getStatus()) && !"USE_CHARACTER_SKILL".equals(actionType))
            this.playerFacingMessage="SERVER_DICE_V1".equals(pendingCheck.getDiceProtocol())?
                    ("ROLLED".equals(pendingCheck.getDiceState())?"服务端已出点，请确认，尚未结算。":"重投已授权，请再次点击判定出点，尚未结算。"):
                    "判定已准备，请投骰并确认最终点数，尚未结算。";
    }

    private String buildPlayerFacingMessage() {
        String typedMessage = buildTypedPlayerFacingMessage();
        if (hasText(typedMessage)) {
            return typedMessage;
        }
        return resolveFallbackLogMessage(logs);
    }

    private List<String> buildPlayerFacingLogs(List<String> rawLogs) {
        if (rawLogs == null || rawLogs.isEmpty()) {
            return List.of();
        }
        return rawLogs.stream()
                .filter(this::hasText)
                .map(ChineseTextMapper::rawMessageText)
                .filter(this::hasText)
                .toList();
    }

    private String buildTypedPlayerFacingMessage() {
        if (GameConstants.RESULT_TYPE_CHECK_ROLL_PENDING.equals(resultType)) {
            return "任务判定已准备，请掷出六面骰并提交点数。";
        }
        if (movement != null) {
            String cellName = cellLabel(
                    movement.getActualTargetCellCode(),
                    movement.getActualTargetCellName(),
                    movement.getActualTargetCellId()
            );
            if (GameConstants.RESULT_TYPE_USE_RAILWAY.equals(resultType)
                    || GameConstants.ACTION_TYPE_USE_RAILWAY.equals(actionType)) {
                return "你乘坐铁路到达了" + cellName + "。";
            }
            return "你移动到了" + cellName + "，移动成功。";
        }

        if (work != null) {
            String message = "你完成了打工，获得" + numberText(work.getRewardCoins()) + "金币。";
            if (Boolean.TRUE.equals(work.getForceEndTurn())) {
                return message + "本次行动后回合结束。";
            }
            return message;
        }

        if (shopBuy != null && shopBuy.getBoughtItem() != null) {
            return "你购买了道具「" + displayName(shopBuy.getBoughtItem().getItemName(), "未知道具")
                    + "」，购买成功。";
        }

        if (shopRefresh != null) {
            return "你刷新了商店商品，花费" + numberText(shopRefresh.getSocialCost()) + "社交点。";
        }

        if (itemSell != null) {
            return "你出售了道具「" + displayName(itemSell.getItemName(), "未知道具")
                    + "」，获得" + numberText(itemSell.getSellPrice()) + "金币。";
        }

        if (itemUse != null) {
            String itemName = displayName(itemUse.getItemName(), "未知道具");
            if (GameConstants.RESULT_TYPE_EQUIP_ITEM.equals(resultType)) {
                return "你装备了道具「" + itemName + "」。";
            }
            if (GameConstants.RESULT_TYPE_UNEQUIP_ITEM.equals(resultType)) {
                return "你收回了装备「" + itemName + "」。";
            }
            if (GameConstants.RESULT_TYPE_DISCARD_ITEM.equals(resultType)) {
                return "你弃置了道具「" + itemName + "」。";
            }
            return "你使用了道具「" + itemName + "」。";
        }

        if (partnerOffer != null) {
            return "你进行了伙伴招募判定，翻开了"
                    + numberText(partnerOffer.getOfferedCount()) + "张伙伴卡。";
        }

        if (partnerRecruit != null) {
            String partnerName = displayName(partnerRecruit.getPartnerName(), "未知伙伴");
            if (Boolean.FALSE.equals(partnerRecruit.getRecruited())) {
                return "你未能招募伙伴「" + partnerName + "」。";
            }
            return "你招募了伙伴「" + partnerName + "」。";
        }

        String questUpdateMessage = buildQuestUpdateMessage();
        if (hasText(questUpdateMessage)) {
            return questUpdateMessage;
        }

        if (questCheck != null) {
            String questName = displayName(questCheck.getQuestName(), questCheck.getPointName(), "当前任务");
            String resultText = checkResultText(questCheck.getCheckLog());
            return "你对任务「" + questName + "」进行了判定，" + resultText + "。";
        }

        if (investigation != null) {
            String pointName = displayName(investigation.getPointName(), "调查点");
            String resultText = Boolean.TRUE.equals(investigation.getSuccess()) ? "调查成功" : "调查失败";
            if (Boolean.TRUE.equals(investigation.getSuccess())
                    && investigation.getEquivalentPrestigeGain() != null
                    && investigation.getEquivalentPrestigeGain() > 0) {
                return "你在「" + pointName + "」" + resultText + "，获得"
                        + investigation.getEquivalentPrestigeGain() + "点折合声望。";
            }
            return "你在「" + pointName + "」" + resultText + "。";
        }

        if (bossProgress != null && bossProgress.getBoss() != null) {
            String bossName = displayName(bossProgress.getBoss().getBossName(), "Boss");
            if (Boolean.TRUE.equals(bossProgress.getDefeated())) {
                return "你完成了对「" + bossName + "」的最终进度，Boss已被击败。";
            }
            String resultText = Boolean.TRUE.equals(bossProgress.getSuccess()) ? "推进成功" : "推进失败";
            return "你挑战了「" + bossName + "」，" + resultText + "。";
        }

        return switch (actionType) {
            case GameConstants.ACTION_TYPE_END_TURN -> "你结束了回合。";
            case GameConstants.ACTION_TYPE_ACCEPT_QUEST -> "你接取了任务。";
            case GameConstants.ACTION_TYPE_REFRESH_QUEST_OFFERS -> "你刷新了公共任务池。";
            case GameConstants.ACTION_TYPE_RESOURCE_EXCHANGE -> "你完成了一次资源交换。";
            case GameConstants.ACTION_TYPE_USE_PARTNER_SKILL -> "你使用了伙伴技能。";
            case GameConstants.ACTION_TYPE_USE_CHARACTER_SKILL -> "你使用了角色技能。";
            case GameConstants.ACTION_TYPE_USE_BOSS_SKILL -> "你使用了Boss技能。";
            case GameConstants.ACTION_TYPE_RESOLVE_BOSS_PENDING_EFFECT -> "你处理了Boss待决效果。";
            case GameConstants.ACTION_TYPE_RESOLVE_TURN_START_EFFECT -> "你处理了回合开始效果。";
            case GameConstants.ACTION_TYPE_CLAIM_SOMBRA_CRYSTAL_HEART -> "你获得了水晶之心。";
            case GameConstants.ACTION_TYPE_SET_CHRYSALIS_INFILTRATION -> "你设置了虫茧女王的渗透目标。";
            case GameConstants.ACTION_TYPE_CHRYSALIS_SWAP_ROYAL_PARTNER -> "你结算了虫茧女王的皇家伙伴交换。";
            default -> null;
        };
    }

    private String buildQuestUpdateMessage() {
        if (questUpdates == null || questUpdates.isEmpty()) {
            return null;
        }

        QuestUpdateVO firstQuest = questUpdates.get(0);
        String questName = displayName(firstQuest.getQuestName(), "当前任务");
        if (GameConstants.ACTION_TYPE_ACCEPT_QUEST.equals(actionType)) {
            return "你接取了任务「" + questName + "」。";
        }
        if (GameConstants.ACTION_TYPE_REFRESH_QUEST_OFFERS.equals(actionType)) {
            return "你刷新了公共任务池。";
        }

        if ("COMPLETED".equalsIgnoreCase(firstQuest.getStatus())) {
            return "你完成了任务「" + questName + "」" + rewardText(firstQuest) + "。";
        }

        if ("READY_TO_SUBMIT".equals(firstQuest.getStatus())) {
            return "任务「" + questName + "」目标已达成，等待你在自己的可行动回合提交领奖。";
        }

        if (firstQuest.getProgress() != null && firstQuest.getTargetCount() != null) {
            return "任务「" + questName + "」进度更新为"
                    + firstQuest.getProgress() + "/" + firstQuest.getTargetCount() + "。";
        }
        return "任务「" + questName + "」已更新。";
    }

    private String rewardText(QuestUpdateVO questUpdate) {
        StringBuilder reward = new StringBuilder();
        if (questUpdate.getRewardCoins() != null && questUpdate.getRewardCoins() > 0) {
            reward.append("，获得").append(questUpdate.getRewardCoins()).append("金币");
        }
        if (questUpdate.getRewardPrestige() != null && questUpdate.getRewardPrestige() > 0) {
            reward.append(reward.isEmpty() ? "，获得" : "、")
                    .append(questUpdate.getRewardPrestige()).append("声望");
        }
        if (questUpdate.getRewardItemNames() != null && !questUpdate.getRewardItemNames().isEmpty()) {
            reward.append(reward.isEmpty() ? "，获得道具" : "、道具")
                    .append("「").append(String.join("」「", questUpdate.getRewardItemNames())).append("」");
        } else if (questUpdate.getRewardItemCount() != null && questUpdate.getRewardItemCount() > 0) {
            if ("SUBMIT_QUEST".equals(actionType)) {
                reward.append("，另有").append(questUpdate.getRewardItemCount()).append("项道具奖励待选择（尚未领取）");
            } else {
                reward.append(reward.isEmpty() ? "，获得" : "、")
                        .append(questUpdate.getRewardItemCount()).append("件道具");
            }
        }
        return reward.toString();
    }

    private String checkResultText(CheckLogVO checkLog) {
        if (checkLog == null || checkLog.getSuccess() == null) {
            return "判定已完成";
        }
        return Boolean.TRUE.equals(checkLog.getSuccess()) ? "判定成功" : "判定失败";
    }

    private String cellLabel(String cellCode, String cellName, Long cellId) {
        if (hasText(cellCode) && hasText(cellName)) {
            return cellCode.toUpperCase() + "「" + cellName + "」";
        }
        if (hasText(cellCode)) {
            return cellCode.toUpperCase();
        }
        if (hasText(cellName)) {
            return "「" + cellName + "」";
        }
        if (cellId == null) {
            return "目标格子";
        }
        return "格子" + cellId;
    }

    private String numberText(Integer value) {
        return String.valueOf(value == null ? 0 : value);
    }

    private String displayName(String firstChoice, String fallback) {
        return hasText(firstChoice) ? firstChoice : fallback;
    }

    private String displayName(String firstChoice, String secondChoice, String fallback) {
        if (hasText(firstChoice)) {
            return firstChoice;
        }
        if (hasText(secondChoice)) {
            return secondChoice;
        }
        return fallback;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String resolveFallbackLogMessage(List<String> logs) {
        if (logs == null || logs.isEmpty()) {
            return null;
        }

        for (String log : logs) {
            if (hasText(log) && looksLikeChineseText(log)) {
                return log;
            }
        }
        return null;
    }

    private boolean looksLikeChineseText(String value) {
        for (int i = 0; i < value.length(); i++) {
            Character.UnicodeScript script = Character.UnicodeScript.of(value.charAt(i));
            if (Character.UnicodeScript.HAN.equals(script)) {
                return true;
            }
        }
        return false;
    }
}
