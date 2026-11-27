package edu.scnu.campuswall.domain.post.adapter.repository;

import edu.scnu.campuswall.domain.post.model.entity.PostSearchDocumentEntity;
import edu.scnu.campuswall.domain.task.model.entity.TaskEntity;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchSyncResultVO;

import java.util.List;

/** 帖子搜索任务及其当前搜索数据的持久化接口。 */
public interface IPostSearchSyncRepository {
    List<TaskEntity> pending(int limit);

    List<PostSearchDocumentEntity> documents(List<String> postIds);

    void finish(PostSearchSyncResultVO result);

    List<PostSearchDocumentEntity> scan(String afterId, String upperId, int limit);
    String upperBound();
    Long lastTaskId();
    List<TaskEntity> changes(Long afterId, int limit);
}
