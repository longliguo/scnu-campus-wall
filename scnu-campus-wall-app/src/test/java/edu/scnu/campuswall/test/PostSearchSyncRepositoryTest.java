package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.post.model.entity.PostSearchSyncTaskEntity;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchSyncResultVO;
import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlPostSearchSyncRepository;
import edu.scnu.campuswall.infrastructure.dao.IPostSearchDocumentDao;
import edu.scnu.campuswall.infrastructure.dao.ITaskDao;
import edu.scnu.campuswall.infrastructure.dao.po.TaskPO;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PostSearchSyncRepositoryTest {
    @Test
    void mapsGenericPersistenceTasksToPostSpecificPendingTasks() {
        ITaskDao tasks = mock(ITaskDao.class);
        MysqlPostSearchSyncRepository repository = new MysqlPostSearchSyncRepository(tasks,
                mock(IPostSearchDocumentDao.class), mock(edu.scnu.campuswall.infrastructure.dao.IProfileDao.class),
                mock(edu.scnu.campuswall.infrastructure.dao.IPostDao.class));
        TaskPO task = new TaskPO();
        task.setId(7L);
        task.setBusinessId("post-id");
        when(tasks.listPendingTasks("post_search_sync", 200)).thenReturn(List.of(task));
        List<PostSearchSyncTaskEntity> result = repository.pending(200);
        assertEquals(7L, result.get(0).id());
        assertEquals("post-id", result.get(0).postId());
        repository.finish(new PostSearchSyncResultVO(7L, true, null));
        repository.finish(new PostSearchSyncResultVO(8L, false, "同步失败"));
        verify(tasks).updateTaskResult(7L, "post_search_sync", 1, null);
        verify(tasks).updateTaskResult(8L, "post_search_sync", 2, "同步失败");
    }
}
