package com.ariaplume.es.work.service.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.rule.check.GameCheckService;
import com.ariaplume.es.rule.check.constant.CheckConstants;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.rule.check.util.CheckPayloadOptions;
import com.ariaplume.es.rule.check.vo.GameCheckResult;
import com.ariaplume.es.work.entity.WorkConfig;
import com.ariaplume.es.work.mapper.WorkConfigMapper;
import com.ariaplume.es.work.service.WorkActionService;
import com.ariaplume.es.work.service.result.WorkActionResult;
import com.ariaplume.es.work.vo.CurrentWorkResponse;
import com.ariaplume.es.work.vo.WorkResultVO;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;

@Service
public class WorkActionServiceImpl implements WorkActionService {

    private static final String ATTRIBUTE_ANY = "ANY";
    private static final Set<String> ATTRIBUTE_TYPES = Set.of(
            "STRENGTH",
            "SPEED",
            "SOCIAL",
            "CHARM",
            "MAGIC",
            "MIND"
    );

    private final WorkConfigMapper workConfigMapper;
    private final GameCheckService gameCheckService;
    private final GamePlayerMapper gamePlayerMapper;
    private final PartnerSkillRuleService partnerSkillRuleService;

    public WorkActionServiceImpl(WorkConfigMapper workConfigMapper,
                                 GameCheckService gameCheckService,
                                 GamePlayerMapper gamePlayerMapper,
                                 PartnerSkillRuleService partnerSkillRuleService) {
        this.workConfigMapper = workConfigMapper;
        this.gameCheckService = gameCheckService;
        this.gamePlayerMapper = gamePlayerMapper;
        this.partnerSkillRuleService = partnerSkillRuleService;
    }

    @Override
    public CurrentWorkResponse getCurrentWork(MapCell currentCell) {
        if (currentCell == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "current cell not found");
        }

        WorkConfig workConfig = workConfigMapper.selectByCellId(currentCell.getId());
        if (workConfig == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "work is not available here");
        }

        return new CurrentWorkResponse(
                currentCell.getId(),
                currentCell.getCellName(),
                workConfig.getAttributeType(),
                workConfig.getDifficulty(),
                workConfig.getSocialCost(),
                workConfig.getRewardCoins()
        );
    }

    @Override
    public WorkActionResult work(Long gameId, GamePlayer gamePlayer, Long stateVersion, Map<String, Object> payload) {
        WorkConfig workConfig = workConfigMapper.selectByCellId(gamePlayer.getCurrentCellId());

        if (workConfig == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "work is not available here");
        }

        if (gamePlayer.getCurrentSocialPoints() == null
                || gamePlayer.getCurrentSocialPoints() < workConfig.getSocialCost()) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH);
        }

        boolean sweetiePaidRerollIfNeeded = CheckPayloadOptions.sweetiePaidRerollIfNeeded(payload)
                && safeInt(gamePlayer.getCurrentSocialPoints()) >= safeInt(workConfig.getSocialCost()) + 1;
        String checkAttributeType = resolveWorkAttributeType(workConfig, payload);
        GameCheckResult checkResult = gameCheckService.performCheck(new GameCheckCommand(
                gameId,
                gamePlayer.getId(),
                gamePlayer.getInitialCharacterId(),
                gamePlayer.getCurrentCellId(),
                stateVersion,
                CheckConstants.CHECK_SOURCE_WORK,
                checkAttributeType,
                workConfig.getDifficulty(),
                null
        ).withSweetiePaidRerollIfNeeded(sweetiePaidRerollIfNeeded));
        CheckLogVO checkLogView = checkResult.getCheckLog();
        boolean success = Boolean.TRUE.equals(checkLogView.getSuccess());
        int workBonusCoins = success
                ? partnerSkillRuleService.resolveSweetAppleWorkCoinBonus(gameId, gamePlayer.getId(), workConfig.getCellId())
                : 0;
        int rewardCoins = success ? workConfig.getRewardCoins() + workBonusCoins : 0;
        GamePlayer latestAfterCheck = gamePlayerMapper.selectById(gamePlayer.getId());
        int currentSocialAfterCheck = safeInt(
                latestAfterCheck == null ? gamePlayer.getCurrentSocialPoints() : latestAfterCheck.getCurrentSocialPoints()
        );
        int coinsBeforeReward = safeInt(latestAfterCheck == null ? gamePlayer.getCoins() : latestAfterCheck.getCoins());
        int prestigeAfter = safeInt(latestAfterCheck == null ? gamePlayer.getPrestige() : latestAfterCheck.getPrestige());
        int remainingSocial = Math.max(0, currentSocialAfterCheck - safeInt(workConfig.getSocialCost()));
        int coinsAfter = coinsBeforeReward + rewardCoins;

        gamePlayerMapper.updateCoinsAndSocialPoints(
                gamePlayer.getId(),
                coinsAfter,
                remainingSocial
        );

        WorkResultVO work = new WorkResultVO(
                workConfig.getSocialCost(),
                remainingSocial,
                rewardCoins,
                coinsAfter,
                checkLogView,
                false
        );
        String message = success ? "work succeeded" : "work failed";
        return new WorkActionResult(
                work,
                checkResult.getResultType(),
                coinsAfter,
                prestigeAfter,
                remainingSocial,
                success,
                message
        );
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private String resolveWorkAttributeType(WorkConfig workConfig, Map<String, Object> payload) {
        String configuredAttribute = workConfig.getAttributeType() == null
                ? ""
                : workConfig.getAttributeType().trim().toUpperCase();
        if (!ATTRIBUTE_ANY.equals(configuredAttribute)) {
            return configuredAttribute;
        }
        if (payload == null || !payload.containsKey("attributeType")) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "任选打工点需要选择判定属性");
        }
        Object rawAttribute = payload.get("attributeType");
        if (rawAttribute instanceof String text && !text.isBlank()) {
            String selectedAttribute = text.trim().toUpperCase();
            if (ATTRIBUTE_TYPES.contains(selectedAttribute)) {
                return selectedAttribute;
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "attributeType 必须是六大基础属性之一");
    }

}
