package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IPostSearchSyncRepository;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchDocumentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchSyncResultVO;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchSyncTaskEntity;
import edu.scnu.campuswall.infrastructure.dao.po.TaskTypeEnum;
import edu.scnu.campuswall.infrastructure.dao.IPostSearchDocumentDao;
import edu.scnu.campuswall.infrastructure.dao.ITaskDao;
import edu.scnu.campuswall.infrastructure.dao.po.PostSearchDocumentPO;
import org.springframework.stereotype.Repository;
import java.util.List;
import edu.scnu.campuswall.infrastructure.dao.po.TaskPO;

/** 帖子投影读取与通用任务持久化分别通过独立 DAO 访问。 */
@Repository
public class MysqlPostSearchSyncRepository implements IPostSearchSyncRepository {
    private static final int STATUS_SUCCESS = 1;
    private static final int STATUS_FAILED = 2;
    private final ITaskDao tasks;
    private final IPostSearchDocumentDao posts;

    public MysqlPostSearchSyncRepository(ITaskDao tasks, IPostSearchDocumentDao posts) {
        this.tasks = tasks;
        this.posts = posts;
    }

    @Override
    public List<PostSearchSyncTaskEntity> pending(int limit) {
        return tasks.listPendingTasks(TaskTypeEnum.POST_SEARCH_SYNC.code(), limit).stream()
                .map((TaskPO row) -> new PostSearchSyncTaskEntity(row.id(), row.businessId())).toList();
    }

    @Override
    public List<PostSearchDocumentEntity> documents(List<String> postIds) {
        return postIds.isEmpty() ? List.of() : posts.listDocumentsByPostIds(postIds).stream().map(this::toDocument).toList();
    }

    @Override
    public void finish(PostSearchSyncResultVO result) {
        tasks.updateTaskResult(result.taskId(), TaskTypeEnum.POST_SEARCH_SYNC.code(),
                result.success() ? STATUS_SUCCESS : STATUS_FAILED, result.errorReason());
    }

    private PostSearchDocumentEntity toDocument(PostSearchDocumentPO row) {
        return new PostSearchDocumentEntity(row.id(), row.content(), row.category(), row.pinned(),
                row.pinOrder(), row.createdAt(), row.removed(), row.authorId());
    }
}
