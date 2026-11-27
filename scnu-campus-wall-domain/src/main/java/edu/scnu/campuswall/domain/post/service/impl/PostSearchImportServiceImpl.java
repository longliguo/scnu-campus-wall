package edu.scnu.campuswall.domain.post.service.impl;

import edu.scnu.campuswall.domain.post.adapter.port.IPostSearchPort;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostSearchSyncRepository;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchSyncCommandEntity;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchImportPageVO;
import edu.scnu.campuswall.domain.post.service.IPostSearchImportService;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchDocumentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchSyncResultVO;
import edu.scnu.campuswall.domain.task.model.entity.TaskEntity;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.Map;

/** 全量扫描按主键分页；变化补齐只读取任务日志，不重试或重置失败任务。 */
@Service
@Profile("local")
public class PostSearchImportServiceImpl implements IPostSearchImportService {
    private static final int BATCH_SIZE = 1000;
    private final IPostSearchSyncRepository repository;
    private final IPostSearchPort search;

    public PostSearchImportServiceImpl(IPostSearchSyncRepository repository, IPostSearchPort search) {
        this.repository = repository;
        this.search = search;
    }

    @Override
    public String upperBound() {
        return repository.upperBound();
    }

    @Override
    public Long lastTaskId() {
        return repository.lastTaskId();
    }

    @Override
    public PostSearchImportPageVO importPage(String afterId, String upperId) {
        List<PostSearchDocumentEntity> documents = repository.scan(afterId, upperId, BATCH_SIZE);
        ArrayList<PostSearchSyncCommandEntity> commands = new ArrayList<PostSearchSyncCommandEntity>(documents.size());
        for (int index = 0; index < documents.size(); index++) {
            commands.add(new PostSearchSyncCommandEntity((long) index + 1, documents.get(index)));
        }
        write(commands);
        return new PostSearchImportPageVO(documents.isEmpty() ? afterId : documents.get(documents.size() - 1).id(),
                0L, documents.size());
    }

    @Override
    public PostSearchImportPageVO importChanges(Long afterId) {
        List<TaskEntity> tasks = repository.changes(afterId, BATCH_SIZE);
        List<String> ids = tasks.stream().map(task -> task.businessId()).distinct().toList();
        Map<String, PostSearchDocumentEntity> documents = repository.documents(ids).stream().collect(Collectors.toMap(
                document -> document.id(), Function.identity(), (first, ignored) -> first));
        List<PostSearchSyncCommandEntity> commands = tasks.stream().map(task -> {
            PostSearchDocumentEntity document = documents.get(task.businessId());
            if (document == null) {
                throw new IllegalStateException("变化补齐的帖子数据不存在");
            }
            return new PostSearchSyncCommandEntity(task.id(), document);
        }).toList();
        write(commands);
        return new PostSearchImportPageVO(null, tasks.isEmpty() ? afterId : tasks.get(tasks.size() - 1).id(), tasks.size());
    }

    private void write(List<PostSearchSyncCommandEntity> commands) {
        if (commands.isEmpty()) {
            return;
        }
        List<PostSearchSyncResultVO> results = search.write(commands);
        if (results.size() != commands.size()) {
            throw new IllegalStateException("导入结果数量不一致，本批进度未推进");
        }
        results.stream().filter(result -> !result.success()).findFirst().ifPresent(result -> {
            throw new IllegalStateException("导入失败，本批进度未推进：" + result.errorReason());
        });
    }
}
