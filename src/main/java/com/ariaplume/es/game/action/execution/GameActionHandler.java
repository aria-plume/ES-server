package com.ariaplume.es.game.action.execution;

import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.vo.GameActionResponse;

import java.util.Set;

public interface GameActionHandler {

    Set<String> supportedActionTypes();

    default boolean supports(String actionType) {
        return supportedActionTypes().contains(actionType);
    }

    GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader);
}
