package edu.scnu.campuswall.domain.post.model.valobj;

/** 数据库分类的业务值，名称和发布资格由分类配置提供。 */
public record CategoryVO(String code, String label, boolean publishable) {}
