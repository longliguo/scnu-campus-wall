package edu.scnu.campuswall.types.exception;

public final class BusinessException extends RuntimeException {
    public enum Kind { INVALID, UNAUTHENTICATED, FORBIDDEN, MISSING }

    private final Kind kind;

    public BusinessException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    public static BusinessException invalid(String message) {
        return new BusinessException(Kind.INVALID, message);
    }

    public static BusinessException missing(String message) {
        return new BusinessException(Kind.MISSING, message);
    }
}
