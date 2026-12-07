package com.dailyschedule.domain.exception;

/** 登录凭据无效或刷新令牌失效（→ HTTP 401）。 */
public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        super("用户名或密码错误");
    }

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
