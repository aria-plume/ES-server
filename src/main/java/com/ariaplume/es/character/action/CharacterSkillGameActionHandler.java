package com.ariaplume.es.character.action;

import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.character.service.result.CharacterSkillUseResult;
import com.ariaplume.es.game.action.execution.GameActionExecutionContext;
import com.ariaplume.es.game.action.execution.GameActionHandler;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

@Service
public class CharacterSkillGameActionHandler implements GameActionHandler {

    private static final String ACTION_COMPLETED_MESSAGE = "action completed";

    private final GameActionSupport gameActionSupport;
    private final CharacterSkillService characterSkillService;

    public CharacterSkillGameActionHandler(GameActionSupport gameActionSupport,
                                           CharacterSkillService characterSkillService) {
        this.gameActionSupport = gameActionSupport;
        this.characterSkillService = characterSkillService;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(GameConstants.ACTION_TYPE_USE_CHARACTER_SKILL);
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        CharacterSkillUseResult useResult = characterSkillService.prepareSkill(
                gameSession,
                gamePlayer,
                request.getPayload()
        );
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_USE_CHARACTER_SKILL,
                ACTION_COMPLETED_MESSAGE
        );

        List<String> logs = new ArrayList<>();
        logs.add(ACTION_COMPLETED_MESSAGE);
        logs.addAll(useResult.getMessages());
        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_USE_CHARACTER_SKILL,
                GameConstants.RESULT_TYPE_USE_CHARACTER_SKILL,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                Collections.emptyList(),
                Collections.emptyList(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }
}
