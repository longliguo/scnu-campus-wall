package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IPostSearchSyncRepository;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchDocumentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchSyncResultVO;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchSyncTaskEntity;
import edu.scnu.campuswall.infrastructure.dao.IPostSearchDocumentDao;
import edu.scnu.campuswall.infrastructure.dao.ITaskDao;
import edu.scnu.campuswall.infrastructure.dao.po.PostPO;
import edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO;
import edu.scnu.campuswall.infrastructure.dao.po.PostCategoryPO;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IPostDao;
import java.util.Map;
import java.util.HashMap;
import org.springframework.stereotype.Repository;
import java.util.List;
import edu.scnu.campuswall.infrastructure.dao.po.TaskPO;

/** 帖子投影读取与通用任务持久化分别通过独立 DAO 访问。 */
@Repository
public class MysqlPostSearchSyncRepository implements IPostSearchSyncRepository {
    private static final String POST_SEARCH_SYNC_TASK_TYPE = "post_search_sync";
    private static final int STATUS_SUCCESS = 1;
    private static final int STATUS_FAILED = 2;
    private final ITaskDao tasks;
    private final IPostSearchDocumentDao posts;
    private final IProfileDao users;
    private final IPostDao categories;

    public MysqlPostSearchSyncRepository(ITaskDao tasks, IPostSearchDocumentDao posts, IProfileDao users, IPostDao categories) {
        this.tasks = tasks;
        this.posts = posts;
        this.users = users;
        this.categories = categories;
    }

    @Override
    public List<PostSearchSyncTaskEntity> pending(int limit) {
        return tasks.listPendingTasks(POST_SEARCH_SYNC_TASK_TYPE, limit).stream()
                .map((TaskPO row) -> new PostSearchSyncTaskEntity(row.getId(), row.getBusinessId())).toList();
    }

    @Override
    public List<PostSearchDocumentEntity> documents(List<String> postIds) {
        if (postIds.isEmpty()) return List.of();
        List<PostPO> rows = posts.listDocumentsByPostIds(postIds);
        if (rows.isEmpty()) return List.of();
        Map<String, String> authors = new HashMap<String, String>();
        for (CampusUserPO user : users.listUsersByIds(rows.stream().map(PostPO::getAuthorId).distinct().toList())) {
            authors.put(user.getId(), user.getUserCode());
        }
        Map<String, String> codes = new HashMap<String, String>();
        for (PostCategoryPO category : categories.listCategoriesByIds(rows.stream().map(PostPO::getCategoryId).distinct().toList())) {
            codes.put(category.getId(), category.getCode());
        }
        return rows.stream().filter((PostPO row) -> authors.containsKey(row.getAuthorId()) && codes.containsKey(row.getCategoryId()))
                .map((PostPO row) -> new PostSearchDocumentEntity(row.getId(), row.getContent(),
                codes.get(row.getCategoryId()), row.getPinned(), row.getPinOrder(), row.getCreateTime(),
                Boolean.TRUE.equals(row.getDeleted()), authors.get(row.getAuthorId()))).toList();
    }

    @Override
    public void finish(PostSearchSyncResultVO result) {
        tasks.updateTaskResult(result.taskId(), POST_SEARCH_SYNC_TASK_TYPE,
                result.success() ? STATUS_SUCCESS : STATUS_FAILED, result.errorReason());
    }

}
