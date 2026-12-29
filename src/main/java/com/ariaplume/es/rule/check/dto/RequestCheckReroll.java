package com.ariaplume.es.rule.check.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;

// 授权请求不接收骰点；新协议由服务端再次出点，旧协议仍只上传最终结果。
public record RequestCheckReroll(@NotBlank String requestId, @NotNull Long stateVersion,
                                 @NotNull @Min(0) @tools.jackson.databind.annotation.JsonDeserialize(using=CheckIntegerDeserializer.Authorization.class) Integer authorizationRound) {
    @com.fasterxml.jackson.annotation.JsonAnySetter
    public void rejectUnknown(String field,Object value) {
        throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.PARAM_INVALID,"重投授权不接收骰点或其他业务参数："+field);
    }
}
