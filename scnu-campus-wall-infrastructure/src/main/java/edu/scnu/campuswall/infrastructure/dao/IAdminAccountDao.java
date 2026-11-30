package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.infrastructure.dao.po.AdminAccountPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface IAdminAccountDao {
    AdminAccountPO getAdminAccountByUsername(@Param("username") String username);
    AdminAccountPO getAdminAccountById(@Param("id") String id);
}
