package edu.scnu.campuswall.domain.profile.model.entity;

import edu.scnu.campuswall.types.exception.BusinessException;

import java.util.Set;

public record ProfileEntity(String id, String nickname, String avatar, String verification, String role) {
    public ProfileEntity withDetails(String name, String image) {
        String normalized = name == null ? "" : name.strip();
        if (normalized.isBlank() || normalized.length() > 24) {
            throw BusinessException.invalid("昵称应为 1 至 24 个字符");
        }
        return new ProfileEntity(id, normalized, image, verification, role);
    }

    public ProfileEntity verifyAs(String identity) {
        if (identity == null || !Set.of("student", "freshman", "alumni").contains(identity)) {
            throw BusinessException.invalid("请选择测试身份和模拟凭证，并勾选联调说明");
        }
        return new ProfileEntity(id, nickname, avatar, "verified", identity);
    }
}
