package com.ariaplume.es.game.engine.pending;
import java.util.*;
// 业务只返回继续/结束要求，由待办层落实原队首。
public record PendingResult(String status,boolean updateReason,String reason,List<Map<String,Object>> candidates){
    public PendingResult{if(candidates!=null)candidates=List.copyOf(candidates);}
}
