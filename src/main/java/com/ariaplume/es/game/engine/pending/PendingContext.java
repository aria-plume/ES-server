package com.ariaplume.es.game.engine.pending;
import java.util.*;
public final class PendingContext implements AutoCloseable {
    private static final ThreadLocal<PendingContext> CURRENT=new ThreadLocal<>();
    private final PendingContext previous;public final long game,id;public PendingResult result;public final List<Runnable> after=new ArrayList<>();
    public PendingContext(long game,long id){this.game=game;this.id=id;previous=CURRENT.get();CURRENT.set(this);}
    private static PendingContext require(long game,long id){var c=CURRENT.get();if(c==null || c.game!=game || c.id!=id)throw new IllegalStateException("待办结果缺少当前处理上下文");return c;}
    public static void finish(long game,long id,String status,boolean update,String reason){require(game,id).result=new PendingResult(status,update,reason,null);}
    public static void refresh(long game,long id,List<Map<String,Object>> candidates,boolean update,String reason){require(game,id).result=new PendingResult(null,update,reason,candidates);}
    public static void afterClose(Runnable action){var c=CURRENT.get();if(c==null)throw new IllegalStateException("缺少待办上下文");c.after.add(action);}
    public static PendingHandling outcome(Object receipt){var c=CURRENT.get();if(c==null)throw new IllegalStateException("缺少待办上下文");return new PendingHandling(receipt,c.result,c.after);}
    public void close(){if(previous==null)CURRENT.remove();else CURRENT.set(previous);}
}
