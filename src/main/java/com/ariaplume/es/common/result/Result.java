package com.ariaplume.es.common.result;

public class Result<T> {

    private Integer code;
    private String msg;
    private String errorCode;
    private T data;

    public Result() {
    }

    private Result(Integer code, String msg, String errorCode, T data) {
        this.code = code;
        this.msg = msg;
        this.errorCode = errorCode;
        this.data = data;
    }

    public static <T> Result<T> success(T data) {
        return new Result<>(1, "success", null, data);
    }

    public static <T> Result<T> success() {
        return new Result<>(1, "success", null, null);
    }

    public static <T> Result<T> fail(String msg) {
        return new Result<>(0, msg, null, null);
    }

    public static <T> Result<T> fail(String msg, String errorCode) {
        return new Result<>(0, msg, errorCode, null);
    }

    public Integer getCode() {
        return code;
    }

    public String getMsg() {
        return msg;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public T getData() {
        return data;
    }
}