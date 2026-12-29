package com.ariaplume.es.common.exception;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.localization.ChineseTextMapper;
import com.ariaplume.es.common.result.Result;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException e) {
        return Result.fail(
                ChineseTextMapper.errorMessageText(e.getMessage(), e.getErrorCode()),
                e.getErrorCode().getCode()
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        String message = "请求参数不合法";

        if (e.getBindingResult().getFieldError() != null) {
            message = e.getBindingResult().getFieldError().getDefaultMessage();
        }

        return Result.fail(message, ErrorCode.PARAM_INVALID.getCode());
    }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public Result<Void> handleUnreadableRequest(org.springframework.http.converter.HttpMessageNotReadableException e) {
        return Result.fail("请求字段或数据格式不合法",ErrorCode.PARAM_INVALID.getCode());
    }

    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        e.printStackTrace();

        return Result.fail(
                ErrorCode.SYSTEM_ERROR.getDefaultMessage(),
                ErrorCode.SYSTEM_ERROR.getCode()
        );
    }
}
