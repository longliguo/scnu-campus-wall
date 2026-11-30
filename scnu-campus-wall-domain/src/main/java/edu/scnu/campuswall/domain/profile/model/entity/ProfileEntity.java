package edu.scnu.campuswall.domain.profile.model.entity;

import edu.scnu.campuswall.types.exception.BusinessException;

import java.util.Set;

public record ProfileEntity(String id, String nickname, String avatar, String verification, String role, boolean banned) {
    public ProfileEntity(String id, String nickname, String avatar, String verification, String role) {
        this(id, nickname, avatar, verification, role, false);
    }
    private static final int MAX_NICKNAME_LENGTH = 24;
    private static final String VERIFIED_STATUS = "verified";

    public boolean isVerified() {
        return VERIFIED_STATUS.equals(verification);
    }

    public void requireActive() {
        if (banned) throw new BusinessException(BusinessException.Kind.FORBIDDEN, "账号已被封禁");
    }

    public ProfileEntity withDetails(String name, String image) {
        String normalized = name == null ? "" : name.strip();
        if (normalized.isBlank() || normalized.length() > MAX_NICKNAME_LENGTH) {
            throw BusinessException.invalid("昵称应为 1 至 24 个字符");
        }
        return new ProfileEntity(id, normalized, image, verification, role, banned);
    }

    public ProfileEntity verifyAs(String identity) {
        if (identity == null || !Set.of("student", "freshman", "alumni").contains(identity)) {
            throw BusinessException.invalid("请选择测试身份和模拟凭证，并勾选联调说明");
        }
        return new ProfileEntity(id, nickname, avatar, VERIFIED_STATUS, identity, banned);
    }
}
