package com.u9.kb.common;

import lombok.Getter;

@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BizException(ErrorCode error) {
        this(error.getCode(), error.getMessage());
    }

    public BizException(ErrorCode error, String message) {
        this(error.getCode(), message);
    }

    public static BizException of(int code, String message) {
        return new BizException(code, message);
    }
}
