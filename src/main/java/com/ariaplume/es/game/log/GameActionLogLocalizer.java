package com.ariaplume.es.game.log;

import com.ariaplume.es.common.localization.ChineseTextMapper;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GameActionLog;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.vo.ActionLogVO;
import com.ariaplume.es.user.entity.AppUser;
import com.ariaplume.es.user.mapper.AppUserMapper;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class GameActionLogLocalizer {

    private final GamePlayerMapper gamePlayerMapper;
    private final AppUserMapper appUserMapper;

    public GameActionLogLocalizer(GamePlayerMapper gamePlayerMapper,
                                  AppUserMapper appUserMapper) {
        this.gamePlayerMapper = gamePlayerMapper;
        this.appUserMapper = appUserMapper;
    }

    public ActionLogVO toLocalizedView(GameActionLog actionLog) {
        String playerName = resolvePlayerName(actionLog.getPlayerId());
        String actionText = ChineseTextMapper.actionText(actionLog.getActionType());
        String resultText = resultText(actionLog.getActionType(), actionLog.getMessage());
        String displayMessage = playerName + "做了" + actionText + "，结果是" + resultText + "。";

        return new ActionLogVO(
                actionLog.getId(),
                actionLog.getGameId(),
                actionLog.getStateVersion(),
                actionLog.getPlayerId(),
                playerName,
                actionLog.getActionType(),
                displayMessage,
                actionLog.getMessage(),
                actionLog.getCreatedAt()
        );
    }

    public List<ActionLogVO> toLocalizedViews(List<GameActionLog> actionLogs) {
        Map<Long, String> playerNames = new HashMap<>();
        return actionLogs.stream()
                .map(actionLog -> toLocalizedView(actionLog, playerNames))
                .toList();
    }

    private ActionLogVO toLocalizedView(GameActionLog actionLog, Map<Long, String> playerNames) {
        String playerName = playerNames.computeIfAbsent(actionLog.getPlayerId(), this::resolvePlayerName);
        String actionText = ChineseTextMapper.actionText(actionLog.getActionType());
        String resultText = resultText(actionLog.getActionType(), actionLog.getMessage());
        String displayMessage = playerName + "做了" + actionText + "，结果是" + resultText + "。";

        return new ActionLogVO(
                actionLog.getId(),
                actionLog.getGameId(),
                actionLog.getStateVersion(),
                actionLog.getPlayerId(),
                playerName,
                actionLog.getActionType(),
                displayMessage,
                actionLog.getMessage(),
                actionLog.getCreatedAt()
        );
    }

    private String resolvePlayerName(Long playerId) {
        if (playerId == null) {
            return "系统";
        }

        GamePlayer gamePlayer = gamePlayerMapper.selectById(playerId);
        if (gamePlayer == null) {
            return "玩家" + playerId;
        }

        AppUser appUser = appUserMapper.selectById(gamePlayer.getUserId());
        if (appUser == null) {
            return "玩家" + playerId;
        }
        if (hasText(appUser.getNickname())) {
            return appUser.getNickname();
        }
        if (hasText(appUser.getUsername())) {
            return appUser.getUsername();
        }
        return "玩家" + playerId;
    }

    private String resultText(String actionType, String rawMessage) {
        String normalized = normalizeRawMessage(rawMessage);
        if (hasText(normalized) && looksLikeChineseText(normalized)) {
            return stripFinalPunctuation(normalized);
        }

        String translatedRaw = ChineseTextMapper.rawMessageText(rawMessage);
        if (hasText(translatedRaw)) {
            return translatedRaw;
        }

        if (GameConstants.ACTION_TYPE_END_TURN.equals(actionType)) {
            return "回合已结束";
        }
        if (GameConstants.ACTION_TYPE_STEAL.equals(actionType)) {
            return "偷窃已结算";
        }
        if (GameConstants.ACTION_TYPE_GAME_FINISHED.equals(actionType)) {
            return "游戏已结束";
        }
        return "行动已完成";
    }

    private String normalizeRawMessage(String rawMessage) {
        if (!hasText(rawMessage)) {
            return null;
        }

        String message = rawMessage.trim()
                .replaceAll("^玩家\\d+\\s*", "")
                .replaceAll("^Player\\s+\\d+\\s*", "")
                .replaceAll("^player\\s+\\d+\\s*", "");
        if (!hasText(message)) {
            return null;
        }
        return message;
    }

    private String stripFinalPunctuation(String value) {
        String result = value.trim();
        while (result.endsWith("。") || result.endsWith(".") || result.endsWith("！") || result.endsWith("!")) {
            result = result.substring(0, result.length() - 1).trim();
        }
        return result;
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

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
