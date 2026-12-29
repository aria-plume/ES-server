package com.ariaplume.es.game.engine.pending;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
public record PendingRequest(long game,long player,Map<String,Object> head,Map<String,Object> payload,List<Map<String,Object>> candidates,Map<String,Object> card,boolean abandon){public long id(){return n(head,"id");}public String kind(){return s(head,"kind");}public String source(){return s(head,"source_type");}}
