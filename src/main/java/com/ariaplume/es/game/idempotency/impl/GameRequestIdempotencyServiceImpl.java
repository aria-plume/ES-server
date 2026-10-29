package com.ariaplume.es.game.idempotency.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.idempotency.GameRequestIdempotencyService;
import com.ariaplume.es.game.idempotency.entity.GameRequestDedup;
import com.ariaplume.es.game.idempotency.mapper.GameRequestDedupMapper;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class GameRequestIdempotencyServiceImpl implements GameRequestIdempotencyService {
    private static final int MAX_REQUEST_ID_LENGTH = 64;
    private final GameRequestDedupMapper mapper;
    private final ObjectMapper objectMapper;

    public GameRequestIdempotencyServiceImpl(GameRequestDedupMapper mapper, ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public String normalizeRequestId(String requestId) {
        // 兼容旧客户端：未传 requestId 时仅为本次请求生成 ID，不承诺跨请求幂等。
        if (requestId == null || requestId.isBlank()) {
            return "legacy-" + UUID.randomUUID();
        }
        String normalized = requestId.trim();
        if (normalized.length() > MAX_REQUEST_ID_LENGTH) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "requestId 不能超过 64 个字符");
        }
        return normalized;
    }

    @Override
    public String hash(Object request) {
        try {
            byte[] json = objectMapper.writeValueAsBytes(request);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public GameRequestDedup begin(Long gameId, Long playerId, String requestId, String requestKind, String requestHash) {
        GameRequestDedup existing = mapper.selectByKey(gameId, playerId, requestId);
        if (existing != null) {
            if (!requestKind.equals(existing.getRequestKind()) || !requestHash.equals(existing.getRequestHash())) {
                throw new BusinessException(ErrorCode.REQUEST_ID_CONFLICT);
            }
            return existing;
        }
        GameRequestDedup created = new GameRequestDedup();
        created.setGameId(gameId);
        created.setPlayerId(playerId);
        created.setRequestId(requestId);
        created.setRequestKind(requestKind);
        created.setRequestHash(requestHash);
        created.setStatus("PROCESSING");
        mapper.insert(created);
        return created;
    }

    @Override
    public <T> T replay(GameRequestDedup record, Class<T> responseType) {
        if (!"COMPLETED".equals(record.getStatus()) || record.getResponseJson() == null) {
            throw new BusinessException(ErrorCode.REQUEST_IN_PROGRESS);
        }
        return objectMapper.readValue(record.getResponseJson(), responseType);
    }

    @Override
    public void complete(GameRequestDedup record, Object response) {
        String json = objectMapper.writeValueAsString(response);
        if (mapper.complete(record.getId(), json) != 1) {
            throw new BusinessException(ErrorCode.REQUEST_IN_PROGRESS);
        }
    }
}
