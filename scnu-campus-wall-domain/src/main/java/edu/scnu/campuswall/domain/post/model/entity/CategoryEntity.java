package edu.scnu.campuswall.domain.post.model.entity;

/** 管理端维护的分类配置；代码创建后保持稳定，暂不替换用户端分类枚举。 */
public record CategoryEntity(String id, String code, String label, int sortOrder, boolean enabled) {}
