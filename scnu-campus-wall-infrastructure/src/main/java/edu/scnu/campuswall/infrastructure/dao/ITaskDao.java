package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.infrastructure.dao.po.TaskPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/** 通用任务持久化，按任务类型隔离业务。 */
@Mapper
public interface ITaskDao {
    int insert(@Param("taskType") String taskType, @Param("businessId") String businessId);
    List<TaskPO> pending(@Param("taskType") String taskType, @Param("limit") int limit);
    List<TaskPO> changes(@Param("taskType") String taskType, @Param("afterId") Long afterId, @Param("limit") int limit);
    Long lastId(@Param("taskType") String taskType);
    int finish(@Param("id") Long id, @Param("taskType") String taskType,
               @Param("status") int status, @Param("errorReason") String errorReason);
}
