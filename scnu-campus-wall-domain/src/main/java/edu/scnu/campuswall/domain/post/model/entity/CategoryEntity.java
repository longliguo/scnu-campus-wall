package edu.scnu.campuswall.domain.post.model.entity;

/** 分类配置；代码创建后保持稳定，名称、排序和发布资格由数据库维护。 */
public record CategoryEntity(String id, String code, String label, int sortOrder, boolean publishable) {}
