package com.ariaplume.es.rule.check.dto;

import jakarta.validation.constraints.*;

// 出点和确认均不接收客户端点数或业务结果；完整请求体参与幂等指纹。
public record ServerDiceRequest(@NotBlank String requestId,@NotNull @Min(0) Long stateVersion,
        @NotNull @Min(0) @tools.jackson.databind.annotation.JsonDeserialize(using=CheckIntegerDeserializer.Authorization.class) Integer authorizationRound){
    @com.fasterxml.jackson.annotation.JsonAnySetter
    public void rejectUnknown(String field,Object value){throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.PARAM_INVALID,"服务端投骰不接收额外字段："+field);}
}
