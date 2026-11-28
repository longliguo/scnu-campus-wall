package edu.scnu.campuswall.infrastructure.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import edu.scnu.campuswall.infrastructure.dao.po.ProfilePO;

/** 用户资料及用户标识查询；登录会话由 IUserSessionDao 持久化。 */
@Mapper
public interface IProfileDao {

    String getUserIdByCode(@Param("code") String code);
    ProfilePO getProfileByCode(@Param("code") String code, @Param("lock") boolean lock);
    List<ProfilePO> listProfilesByCodes(@Param("codes") List<String> codes);
    int updateProfile(@Param("code") String code, @Param("nickname") String nickname,
                      @Param("avatarId") String avatarId, @Param("verification") String verification,
                      @Param("role") String role);
}
