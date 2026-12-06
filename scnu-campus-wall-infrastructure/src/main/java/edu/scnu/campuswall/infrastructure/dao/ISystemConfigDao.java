package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.infrastructure.dao.po.SystemConfigPO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ISystemConfigDao {
    List<SystemConfigPO> listAuditConfigs();
    int updateSystemConfig(@Param("key") String key, @Param("value") String value);
}
