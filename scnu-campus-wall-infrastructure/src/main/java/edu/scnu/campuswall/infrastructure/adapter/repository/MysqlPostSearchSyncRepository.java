package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IPostSearchSyncRepository;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchDocumentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchSyncResultVO;
import edu.scnu.campuswall.domain.task.model.entity.TaskEntity;
import edu.scnu.campuswall.domain.task.model.valobj.TaskTypeEnumVO;
import edu.scnu.campuswall.infrastructure.dao.IPostSearchDao;
import edu.scnu.campuswall.infrastructure.dao.ITaskDao;
import edu.scnu.campuswall.infrastructure.dao.po.PostSearchDocumentPO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import java.util.List;

/** 帖子投影读取与通用任务持久化分别通过独立 DAO 访问。 */
@Repository
@Profile("local")
public class MysqlPostSearchSyncRepository implements IPostSearchSyncRepository {
    private static final int STATUS_SUCCESS = 1;
    private static final int STATUS_FAILED = 2;
    private final ITaskDao tasks;
    private final IPostSearchDao posts;

    public MysqlPostSearchSyncRepository(ITaskDao tasks, IPostSearchDao posts) {
        this.tasks = tasks;
        this.posts = posts;
    }

    @Override
    public List<TaskEntity> pending(int limit) {
        return tasks.pending(TaskTypeEnumVO.POST_SEARCH_SYNC.code(), limit).stream()
                .map(row -> new TaskEntity(row.id(), row.businessId())).toList();
    }

    @Override
    public List<PostSearchDocumentEntity> documents(List<String> postIds) {
        return postIds.isEmpty() ? List.of() : posts.documents(postIds).stream().map(this::toDocument).toList();
    }

    @Override
    public void finish(PostSearchSyncResultVO result) {
        tasks.finish(result.taskId(), TaskTypeEnumVO.POST_SEARCH_SYNC.code(),
                result.success() ? STATUS_SUCCESS : STATUS_FAILED, result.errorReason());
    }

    @Override
    public List<PostSearchDocumentEntity> scan(String afterId, String upperId, int limit) {
        return posts.scan(afterId, upperId, limit).stream().map(this::toDocument).toList();
    }

    @Override
    public String upperBound() {
        return posts.upperBound();
    }

    @Override
    public Long lastTaskId() {
        return tasks.lastId(TaskTypeEnumVO.POST_SEARCH_SYNC.code());
    }

    @Override
    public List<TaskEntity> changes(Long afterId, int limit) {
        return tasks.changes(TaskTypeEnumVO.POST_SEARCH_SYNC.code(), afterId, limit).stream()
                .map(row -> new TaskEntity(row.id(), row.businessId())).toList();
    }

    private PostSearchDocumentEntity toDocument(PostSearchDocumentPO row) {
        return new PostSearchDocumentEntity(row.id(), row.content(), row.category(), row.pinned(),
                row.pinOrder(), row.createdAt(), row.removed(), row.authorId());
    }
}
