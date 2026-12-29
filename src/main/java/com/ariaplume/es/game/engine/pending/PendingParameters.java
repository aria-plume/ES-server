package com.ariaplume.es.game.engine.pending;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import java.util.*;
public final class PendingParameters {
    private PendingParameters(){}
    public static long number(Map<String,Object> payload,String key) {
        Object value=payload.get(key);
        if(!(value instanceof Number n))throw new BusinessException(ErrorCode.PARAM_INVALID,"缺少整数参数："+key);
        return n.longValue();
    }
    public static long positive(Map<String,Object> payload,String key) {
        Object v=payload.get(key);
        if((v instanceof Integer || v instanceof Long) && ((Number)v).longValue()>0)return ((Number)v).longValue();
        throw new BusinessException(ErrorCode.PARAM_INVALID,key+"必须是正整数");
    }
}
