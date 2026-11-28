package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.infrastructure.dao.po.TaskPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/** 通用任务持久化，按任务类型隔离业务，不执行任务。 */
@Mapper
public interface ITaskDao {
    int insertTask(@Param("taskType") String taskType, @Param("businessId") String businessId);
    List<TaskPO> listPendingTasks(@Param("taskType") String taskType, @Param("limit") int limit);
    int updateTaskResult(@Param("id") Long id, @Param("taskType") String taskType,
               @Param("status") int status, @Param("errorReason") String errorReason);
}
