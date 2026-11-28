package edu.scnu.campuswall.domain.post.service.impl;

import edu.scnu.campuswall.domain.post.adapter.port.IPostSearchPort;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostSearchSyncRepository;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchDocumentEntity;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchSyncCommandEntity;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchSyncResultVO;
import edu.scnu.campuswall.domain.post.service.IPostSearchSyncService;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchSyncTaskEntity;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.List;
import java.util.Map;

/**
 * 单消费者同步：每条任务独立确认，失败任务不自动重试。
 */
@Service
public class PostSearchSyncServiceImpl implements IPostSearchSyncService {
    private static final int BATCH_SIZE = 200;

    private final IPostSearchSyncRepository repository;
    private final IPostSearchPort search;

    public PostSearchSyncServiceImpl(IPostSearchSyncRepository repository, IPostSearchPort search) {
        this.repository = repository;
        this.search = search;
    }

    @Override
    public void syncPendingTasks() {
        List<PostSearchSyncTaskEntity> tasks = repository.pending(BATCH_SIZE);
        if (tasks.isEmpty()) {
            return;
        }
        List<String> postIds = tasks.stream().map((PostSearchSyncTaskEntity task) -> task.postId()).distinct().toList();
        Map<String, PostSearchDocumentEntity> documents =
                repository.documents(postIds).stream().collect(Collectors.toMap(
                        PostSearchDocumentEntity::id, Function.identity(), (PostSearchDocumentEntity first, PostSearchDocumentEntity ignored) -> first));
        ArrayList<PostSearchSyncCommandEntity> commands = new ArrayList<PostSearchSyncCommandEntity>(tasks.size());
        for (PostSearchSyncTaskEntity task : tasks) {
            PostSearchDocumentEntity document = documents.get(task.postId());
            if (document == null) {
                repository.finish(new PostSearchSyncResultVO(task.id(), false, "帖子数据不存在"));
            } else {
                commands.add(new PostSearchSyncCommandEntity(task.id(), document));
            }
        }
        if (!commands.isEmpty()) {
            search.write(commands).forEach(repository::finish);
        }
    }
}
