package edu.scnu.campuswall.domain.admin.model.entity;

/** 后台独立登录账号；密码摘要仅供认证适配器使用。 */
public record AdminAccountEntity(String id, String username, String passwordHash) {
    @Override
    public String toString() { return "AdminAccountEntity[credentials omitted]"; }
}
