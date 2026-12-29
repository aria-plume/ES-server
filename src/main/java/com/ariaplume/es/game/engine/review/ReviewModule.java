package com.ariaplume.es.game.engine.review;

import java.util.*;

// 本地未审核模块的窄接口；资格、事务、互斥及版本仍由正式引擎统一控制。
public interface ReviewModule {
    default String key(){return getClass().getSimpleName();}
    default Set<String> actions(){return Set.of();}
    default String reason(long game,long player,String action){return null;}
    default String actionBlock(long game,long player,String action){return null;}
    // 只在一次行动列表计算内复用；提交仍由原入口在锁内重新读取。
    record ActionPolicy(java.util.function.Function<String,String> reason,java.util.function.Function<String,String> block){}
    default ActionPolicy actionPolicy(long game,long player,Map<String,Object> head){
        return new ActionPolicy(a->reason(game,player,a),a->actionBlock(game,player,a));
    }
    default Map<String,Object> view(long game,long player){return Map.of();}
    default Map<String,Object> execute(long game,long player,String action,Map<String,Object> payload){throw new IllegalArgumentException("模块未实现行动："+action);}
    default void fact(long game,long player,String event,Map<String,Object> metadata){}
    default void start(long game,long player){}
    default void end(long game,long player){}
    default void initialize(long game){}
}
