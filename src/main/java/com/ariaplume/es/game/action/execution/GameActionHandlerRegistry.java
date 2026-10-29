package com.ariaplume.es.game.action.execution;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class GameActionHandlerRegistry {

    private final Map<String, GameActionHandler> handlersByActionType;

    public GameActionHandlerRegistry(List<GameActionHandler> handlers) {
        this.handlersByActionType = new HashMap<>();
        for (GameActionHandler handler : handlers) {
            for (String actionType : handler.supportedActionTypes()) {
                GameActionHandler previous = handlersByActionType.put(actionType, handler);
                if (previous != null) {
                    throw new IllegalStateException("duplicate game action handler: " + actionType);
                }
            }
        }
    }

    public GameActionHandler requireHandler(String actionType) {
        GameActionHandler handler = handlersByActionType.get(actionType);
        if (handler == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE);
        }
        return handler;
    }
}
