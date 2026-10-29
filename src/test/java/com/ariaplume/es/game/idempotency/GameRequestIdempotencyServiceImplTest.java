package com.ariaplume.es.game.idempotency;

import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.idempotency.entity.GameRequestDedup;
import com.ariaplume.es.game.idempotency.impl.GameRequestIdempotencyServiceImpl;
import com.ariaplume.es.game.idempotency.mapper.GameRequestDedupMapper;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GameRequestIdempotencyServiceImplTest {

    private final GameRequestDedupMapper mapper = mock(GameRequestDedupMapper.class);
    private final GameRequestIdempotencyServiceImpl service =
            new GameRequestIdempotencyServiceImpl(mapper, new ObjectMapper());

    @Test
    void 相同请求返回已存在记录() {
        GameRequestDedup existing = record("ACTION", "hash", "COMPLETED");
        when(mapper.selectByKey(1L, 2L, "req-1")).thenReturn(existing);

        GameRequestDedup result = service.begin(1L, 2L, "req-1", "ACTION", "hash");

        assertEquals(existing, result);
    }

    @Test
    void 同一请求号不同内容被拒绝() {
        when(mapper.selectByKey(1L, 2L, "req-1"))
                .thenReturn(record("ACTION", "old-hash", "COMPLETED"));

        assertThrows(BusinessException.class,
                () -> service.begin(1L, 2L, "req-1", "ACTION", "new-hash"));
    }

    @Test
    void 完成记录可以重放首次响应() {
        GameRequestDedup existing = record("ACTION", "hash", "COMPLETED");
        existing.setResponseJson("{\"value\":7}");

        SampleResponse response = service.replay(existing, SampleResponse.class);

        assertEquals(7, response.value());
    }

    @Test
    void 首次请求写入处理中记录() {
        when(mapper.selectByKey(1L, 2L, "req-1")).thenReturn(null);

        GameRequestDedup created = service.begin(1L, 2L, "req-1", "ACTION", "hash");

        assertEquals("PROCESSING", created.getStatus());
        verify(mapper).insert(created);
    }

    private GameRequestDedup record(String kind, String hash, String status) {
        GameRequestDedup record = new GameRequestDedup();
        record.setId(9L);
        record.setRequestKind(kind);
        record.setRequestHash(hash);
        record.setStatus(status);
        return record;
    }

    private record SampleResponse(int value) {
    }
}
