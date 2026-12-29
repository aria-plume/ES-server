package com.ariaplume.es.game.engine.pending;
import java.util.*;
// 通用业务回执不绑定伙伴类型，旧HTTP适配层按原DTO取出招募支付。
public record PendingHandling(Object receipt,PendingResult transition,List<Runnable> afterClose){public PendingHandling{afterClose=List.copyOf(afterClose);}}
