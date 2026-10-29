package com.ariaplume.es.game.idempotency;

import com.ariaplume.es.game.idempotency.entity.GameRequestDedup;

public interface GameRequestIdempotencyService {
    String normalizeRequestId(String requestId);
    String hash(Object request);
    GameRequestDedup begin(Long gameId, Long playerId, String requestId, String requestKind, String requestHash);
    <T> T replay(GameRequestDedup record, Class<T> responseType);
    void complete(GameRequestDedup record, Object response);
}
