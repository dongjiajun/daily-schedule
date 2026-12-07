package com.dailyschedule.domain.pet;

/**
 * 宠物领域异常体系，由 API 层 {@code GlobalExceptionHandler} 映射为 HTTP 状态码。
 */
public sealed abstract class PetDomainException extends RuntimeException
    permits PetDomainException.NotFound,
            PetDomainException.AlreadyExists,
            PetDomainException.ItemNotFound,
            PetDomainException.NoFoodAvailable,
            PetDomainException.RuleViolation {

    protected PetDomainException(String message) {
        super(message);
    }

    public static final class NotFound extends PetDomainException {
        public NotFound(String message) { super(message); }
    }

    public static final class AlreadyExists extends PetDomainException {
        public AlreadyExists(String message) { super(message); }
    }

    public static final class ItemNotFound extends PetDomainException {
        public ItemNotFound(String message) { super(message); }
    }

    public static final class NoFoodAvailable extends PetDomainException {
        public NoFoodAvailable(String message) { super(message); }
    }

    public static final class RuleViolation extends PetDomainException {
        public RuleViolation(String message) { super(message); }
    }
}
