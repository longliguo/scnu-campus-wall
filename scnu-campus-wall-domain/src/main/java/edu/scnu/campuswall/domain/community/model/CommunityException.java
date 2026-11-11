package edu.scnu.campuswall.domain.community.model;

public final class CommunityException extends RuntimeException {
    public enum Kind { INVALID, UNAUTHENTICATED, FORBIDDEN, MISSING }

    private final Kind kind;

    public CommunityException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    public static CommunityException invalid(String message) {
        return new CommunityException(Kind.INVALID, message);
    }

    public static CommunityException missing(String message) {
        return new CommunityException(Kind.MISSING, message);
    }
}
