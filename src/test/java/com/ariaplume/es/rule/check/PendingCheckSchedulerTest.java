package com.ariaplume.es.rule.check;

import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.time.LocalDateTime;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class PendingCheckSchedulerTest {

    @Mock private PendingGameCheckMapper pendingGameCheckMapper;
    @Mock private PendingCheckService pendingCheckService;

    @Test
    void 单个超时判定失败不会阻塞同批其他判定() {
        when(pendingGameCheckMapper.selectExpiredPage(any(), isNull(), eq(0L), eq(50)))
                .thenReturn(List.of(check(1L), check(2L)));
        doThrow(new IllegalStateException("test")).when(pendingCheckService).processExpiredCheck(1L);
        PendingCheckScheduler scheduler = new PendingCheckScheduler(pendingGameCheckMapper, pendingCheckService);

        scheduler.processExpiredChecks();

        InOrder order = inOrder(pendingCheckService);
        order.verify(pendingCheckService).processExpiredCheck(1L);
        order.verify(pendingCheckService).processExpiredCheck(2L);
        verify(pendingGameCheckMapper).selectExpiredPage(any(), isNull(), eq(0L), eq(50));
    }

    @Test
    void 游标跨调度延续单轮上限完成后回头重试() {
        var all = java.util.stream.LongStream.rangeClosed(1, 251).mapToObj(this::check).toList();
        when(pendingGameCheckMapper.selectExpiredPage(any(), any(), anyLong(), anyInt()))
                .thenAnswer(inv -> {
                    long after = inv.getArgument(2); int limit = inv.getArgument(3);
                    return all.stream().filter(c -> c.getId() > after).limit(limit).toList();
                });
        var scheduler = new PendingCheckScheduler(pendingGameCheckMapper, pendingCheckService);
        scheduler.processExpiredChecks();
        verify(pendingCheckService, times(200)).processExpiredCheck(anyLong());
        verify(pendingCheckService, never()).processExpiredCheck(201L);
        scheduler.processExpiredChecks();
        verify(pendingCheckService).processExpiredCheck(251L);
        verify(pendingCheckService).processExpiredCheck(1L);
        scheduler.processExpiredChecks();
        verify(pendingCheckService, times(2)).processExpiredCheck(1L);
    }

    @Test
    void 损坏游标有独立预算不阻塞普通到期扫描() {
        var damaged = java.util.stream.LongStream.rangeClosed(1, 121).mapToObj(this::check).toList();
        when(pendingGameCheckMapper.selectDamagedPage(anyLong(), anyInt())).thenAnswer(inv -> {
            long after = inv.getArgument(0); int limit = inv.getArgument(1);
            return damaged.stream().filter(c -> c.getId() > after).limit(limit).toList();
        });
        when(pendingGameCheckMapper.selectExpiredPage(any(), isNull(), eq(0L), eq(50)))
                .thenReturn(List.of(check(999L)));
        var scheduler = new PendingCheckScheduler(pendingGameCheckMapper, pendingCheckService);
        scheduler.processExpiredChecks();
        verify(pendingCheckService, times(100)).cancelDamagedCheck(anyLong());
        verify(pendingCheckService).processExpiredCheck(999L);
        scheduler.processExpiredChecks();
        verify(pendingCheckService).cancelDamagedCheck(121L);
    }

    @Test
    void 查询技术失败不会取消记录且后续调度会重试() {
        when(pendingGameCheckMapper.selectDamagedPage(0, 50)).thenThrow(new IllegalStateException("数据库暂不可用")).thenReturn(List.of());
        when(pendingGameCheckMapper.selectExpiredPage(any(), isNull(), eq(0L), eq(50)))
                .thenThrow(new IllegalStateException("锁等待超时")).thenReturn(List.of(check(2L)));
        var scheduler = new PendingCheckScheduler(pendingGameCheckMapper, pendingCheckService);
        scheduler.processExpiredChecks();
        verifyNoInteractions(pendingCheckService);
        scheduler.processExpiredChecks();
        verify(pendingCheckService).processExpiredCheck(2L);
        verify(pendingCheckService, never()).cancelDamagedCheck(anyLong());
    }

    @Test
    void 同条失败限频且隐藏异常消息但保留栈帧及定位字段() {
        when(pendingGameCheckMapper.selectExpiredPage(any(), isNull(), eq(0L), eq(50)))
                .thenReturn(List.of(check(1L)));
        var failure = new IllegalStateException("jdbc:mysql://secret-host/db?user=secret&password=secret");
        doThrow(failure).when(pendingCheckService).processExpiredCheck(1L);
        Logger logger = (Logger) LoggerFactory.getLogger(PendingCheckScheduler.class);
        var capture = new ListAppender<ILoggingEvent>(); capture.start(); logger.addAppender(capture);
        try {
            var scheduler = new PendingCheckScheduler(pendingGameCheckMapper, pendingCheckService);
            scheduler.processExpiredChecks(); scheduler.processExpiredChecks();
            assertEquals(1, capture.list.size());
            var logged = capture.list.get(0);
            assertTrue(logged.getFormattedMessage().contains("gameId=7"));
            assertTrue(logged.getFormattedMessage().contains("checkId=1"));
            assertFalse(logged.getThrowableProxy().getMessage().contains("secret"));
            assertEquals(failure.getStackTrace()[0], logged.getThrowableProxy().getStackTraceElementProxyArray()[0].getStackTraceElement());
        } finally { logger.detachAppender(capture); capture.stop(); }
    }

    private PendingGameCheck check(long id) {
        var check = new PendingGameCheck(); check.setId(id); check.setGameId(7L);
        check.setExpiresAt(LocalDateTime.of(2026, 1, 1, 0, 0)); return check;
    }

    @Test
    void 大量不同失败有全局日志预算但仍继续处理后续记录() {
        when(pendingGameCheckMapper.selectExpiredPage(any(), isNull(), eq(0L), eq(50)))
                .thenReturn(java.util.stream.LongStream.rangeClosed(1, 25).mapToObj(this::check).toList());
        doThrow(new IllegalStateException("预期批量失败")).when(pendingCheckService).processExpiredCheck(anyLong());
        Logger logger = (Logger) LoggerFactory.getLogger(PendingCheckScheduler.class);
        var capture = new ListAppender<ILoggingEvent>(); capture.start(); logger.addAppender(capture);
        boolean additive = logger.isAdditive(); logger.setAdditive(false);
        try {
            new PendingCheckScheduler(pendingGameCheckMapper, pendingCheckService).processExpiredChecks();
            verify(pendingCheckService, times(25)).processExpiredCheck(anyLong());
            assertEquals(20, capture.list.size());
        } finally { logger.setAdditive(additive); logger.detachAppender(capture); capture.stop(); }
    }
}
