package edu.scnu.campuswall.infrastructure.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Map;

@Mapper
public interface IProfileDao {
    Map<String, Object> findProfile(@Param("code") String code, @Param("lock") boolean lock);
    int updateProfile(@Param("code") String code, @Param("nickname") String nickname,
                      @Param("avatarId") String avatarId, @Param("verification") String verification,
                      @Param("role") String role);
    int createSession(@Param("userId") String userId, @Param("tokenHash") byte[] tokenHash);
    String findSessionOwner(@Param("tokenHash") byte[] tokenHash);
}
