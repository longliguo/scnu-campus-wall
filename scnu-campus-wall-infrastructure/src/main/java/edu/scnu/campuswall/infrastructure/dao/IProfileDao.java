package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 用户资料及用户标识查询；登录会话由 IUserSessionDao 持久化。 */
@Mapper
public interface IProfileDao {

    String getUserIdByCode(@Param("code") String code);
    CampusUserPO getProfileByCode(@Param("code") String code, @Param("lock") boolean lock);
    List<CampusUserPO> listProfilesByCodes(@Param("codes") List<String> codes);
    int updateProfile(@Param("row") CampusUserPO row);
    List<CampusUserPO> listUsersByIds(@Param("ids") List<String> ids);
    String getUserCodeById(@Param("id") String id);
}
