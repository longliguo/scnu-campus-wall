package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 用户资料及用户标识查询；登录会话由 IUserSessionDao 持久化。 */
@Mapper
public interface IProfileDao {

    /** 仅返回有效用户；事务内持有共享锁，与注销使用的排他锁协调。 */
    String getUserIdByCode(@Param("code") String code);
    CampusUserPO getProfileByCode(@Param("code") String code, @Param("lock") boolean lock);
    List<CampusUserPO> listProfilesByCodes(@Param("codes") List<String> codes);
    int updateProfile(@Param("row") CampusUserPO row);
    List<CampusUserPO> listUsersByIds(@Param("ids") List<String> ids);
    String getUserCodeById(@Param("id") String id);
    int updateUserDeleted(@Param("code") String code);
    List<CampusUserPO> listUsersForModeration(@Param("keyword") String keyword, @Param("limit") int limit,
            @Param("cursor") edu.scnu.campuswall.types.paging.PagePositionVO cursor);
    int updateUserBanned(@Param("code") String code, @Param("banned") boolean banned);
    List<CampusUserPO> listUsersForModerationPage(@Param("keyword") String keyword, @Param("limit") int limit,
            @Param("offset") long offset);
    long countUsersForModeration(@Param("keyword") String keyword);
}
