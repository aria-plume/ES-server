package com.ariaplume.es.rule.check;

import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class PendingCheckScheduler {

    private static final Logger log = LoggerFactory.getLogger(PendingCheckScheduler.class);
    private static final int BATCH_SIZE = 50;
    private static final int EXPIRED_BUDGET = 200;
    private static final int DAMAGED_BUDGET = 100;
    private static final long LOG_INTERVAL_MS = 60_000;
    private final PendingGameCheckMapper mapper;
    private final PendingCheckService service;
    private LocalDateTime cutoff;
    private LocalDateTime afterExpiry;
    private long afterExpiredId;
    private long afterDamagedId;
    private final Map<String, Long> lastFailureLog = new LinkedHashMap<>();
    private long logWindowStart;
    private int detailedFailures;
    private int suppressedFailures;

    public PendingCheckScheduler(PendingGameCheckMapper pendingGameCheckMapper,
                                 PendingCheckService pendingCheckService) {
        this.mapper = pendingGameCheckMapper;
        this.service = pendingCheckService;
    }

    @Scheduled(fixedDelayString = "${es.game.pending-check.scan-delay-ms:1000}",
            initialDelayString = "${es.game.pending-check.initial-delay-ms:3000}")
    public synchronized void processExpiredChecks() {
        scanDamaged();
        scanExpired();
    }

    private void scanDamaged() {
        try {
            int remaining = DAMAGED_BUDGET;
            while (remaining > 0) {
                int limit = Math.min(BATCH_SIZE, remaining);
                var page = mapper.selectDamagedPage(afterDamagedId, limit);
                for (PendingGameCheck check : page) {
                    try { service.cancelDamagedCheck(check.getId()); }
                    catch (Exception failure) { report("damaged", check, failure); }
                    // 技术失败也越过本条，本轮结束后再回头重试，不让失败前缀饿死后续记录。
                    afterDamagedId = check.getId();
                }
                remaining -= page.size();
                if (page.size() < limit) { afterDamagedId = 0; break; }
            }
        } catch (Exception failure) { report("damaged-query", null, failure); }
    }

    private void scanExpired() {
        if (cutoff == null) cutoff = LocalDateTime.now();
        try {
            int remaining = EXPIRED_BUDGET;
            while (remaining > 0) {
                int limit = Math.min(BATCH_SIZE, remaining);
                var page = mapper.selectExpiredPage(cutoff, afterExpiry, afterExpiredId, limit);
                for (PendingGameCheck check : page) {
                    try { service.processExpiredCheck(check.getId()); }
                    catch (Exception failure) { report("expired", check, failure); }
                    afterExpiry = check.getExpiresAt();
                    afterExpiredId = check.getId();
                }
                remaining -= page.size();
                if (page.size() < limit) {
                    // 固定截止时间的一轮完成；下一次调度重新扫描，包含暂时失败和新到期记录。
                    cutoff = null; afterExpiry = null; afterExpiredId = 0;
                    break;
                }
            }
        } catch (Exception failure) { report("expired-query", null, failure); }
    }

    private void report(String stage, PendingGameCheck check, Exception failure) {
        long now = System.currentTimeMillis();
        String key = stage + ":" + (check == null ? "query" : check.getId());
        Long previous = lastFailureLog.get(key);
        if (previous != null && now - previous < LOG_INTERVAL_MS) return;
        if (now - logWindowStart >= LOG_INTERVAL_MS) {
            if (suppressedFailures > 0) log.warn("待掷骰维护上个日志窗口抑制了 {} 次重复/批量异常；记录仍保留供重试", suppressedFailures);
            logWindowStart = now; detailedFailures = 0; suppressedFailures = 0;
        }
        // 大量不同坏记录也有全局日志上限，避免限频缓存淘汰后持续刷屏。
        if (detailedFailures >= 20) { suppressedFailures++; return; }
        detailedFailures++;
        if (lastFailureLog.size() >= 1024 && !lastFailureLog.containsKey(key)) {
            lastFailureLog.remove(lastFailureLog.keySet().iterator().next());
        }
        lastFailureLog.put(key, now);
        log.error("待掷骰维护失败，stage={}，gameId={}，checkId={}；保留记录，下轮重试",
                stage, check == null ? null : check.getGameId(), check == null ? null : check.getId(),
                safeStack(failure, new IdentityHashMap<>()));
    }

    private Throwable safeStack(Throwable failure, IdentityHashMap<Throwable, Boolean> visited) {
        // 保留原始栈帧与原因类型，不输出可能含 JDBC URL、账号或密码的异常消息。
        if (visited.put(failure, true) != null) return null;
        RuntimeException safe = new RuntimeException(failure.getClass().getName() + "（异常消息已隐藏）");
        safe.setStackTrace(failure.getStackTrace());
        if (failure.getCause() != null) safe.initCause(safeStack(failure.getCause(), visited));
        for (Throwable suppressed : failure.getSuppressed()) {
            Throwable copy = safeStack(suppressed, visited);
            if (copy != null) safe.addSuppressed(copy);
        }
        return safe;
    }
}
