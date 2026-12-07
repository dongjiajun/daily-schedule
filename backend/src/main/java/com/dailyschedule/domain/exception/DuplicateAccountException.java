package com.dailyschedule.domain.exception;

/** 用户名或邮箱重复冲突（→ HTTP 409）。 */
public class DuplicateAccountException extends RuntimeException {
    public DuplicateAccountException(String message) {
        super(message);
    }
}
