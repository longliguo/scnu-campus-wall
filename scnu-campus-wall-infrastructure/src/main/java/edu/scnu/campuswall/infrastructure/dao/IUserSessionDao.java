package edu.scnu.campuswall.infrastructure.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 登录会话写入和有效会话归属查询，不维护用户资料。 */
@Mapper
public interface IUserSessionDao {
    int insertSession(@Param("userId") String userId, @Param("tokenHash") byte[] tokenHash);

    String getSessionOwnerByTokenHash(@Param("tokenHash") byte[] tokenHash);
    int deleteSessionsByUserId(@Param("userId") String userId);
}
