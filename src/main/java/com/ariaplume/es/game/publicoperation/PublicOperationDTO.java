package com.ariaplume.es.game.publicoperation;

import java.util.*;

// 对外记录只含明确白名单，不暴露数据库幂等键及请求指纹。
public final class PublicOperationDTO {
    private PublicOperationDTO(){}
    public record Operation(long gameId,long operationSeq,String cursor,String operationId,String flowId,Long actorPlayerId,
            String operationType,String origin,Map<String,Object> payload,String createdAt){}
    public record Marker(long gameId,long operationSeq,String cursor){}
    public record Snapshot(long gameId,long operationSeq,String cursor,Map<String,Object> view){}
    public record Page(long gameId,String nextCursor,List<Operation> operations,boolean hasMore){}
    public record PreviewRequest(@jakarta.validation.constraints.NotBlank String requestId,@jakarta.validation.constraints.NotBlank String actionType,
            Long questId,Long playerQuestId,Long targetCellId,String attributeType){
        @com.fasterxml.jackson.annotation.JsonAnySetter public void rejectUnknown(String field,Object value){throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.PARAM_INVALID,"公共预览不接收额外字段："+field);}
    }
    public record CloseRequest(@jakarta.validation.constraints.NotBlank String requestId,@jakarta.validation.constraints.NotBlank String flowId){
        @com.fasterxml.jackson.annotation.JsonAnySetter public void rejectUnknown(String field,Object value){throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.PARAM_INVALID,"公共关闭不接收额外字段："+field);}
    }
    public record PreviewReceipt(String flowId,boolean changed,long operationSeq,String cursor){}
}
