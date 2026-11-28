package edu.scnu.campuswall.test;

import org.mockito.invocation.InvocationOnMock;
import edu.scnu.campuswall.domain.post.adapter.port.IPostSearchPort;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostSearchSyncRepository;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchDocumentEntity;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchSyncTaskEntity;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchSyncResultVO;
import edu.scnu.campuswall.domain.post.service.impl.PostSearchSyncServiceImpl;
import edu.scnu.campuswall.trigger.job.PostSearchSyncJob;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class PostSearchSyncTest {
    @Test
    void confirmsEachTaskIndependentlyAndKeepsDuplicatePostTasks() {
        IPostSearchSyncRepository repository = mock(IPostSearchSyncRepository.class);
        IPostSearchPort port = mock(IPostSearchPort.class);
        when(repository.pending(200)).thenReturn(List.of(
                new PostSearchSyncTaskEntity(1L, "p1"), new PostSearchSyncTaskEntity(2L, "p1"),
                new PostSearchSyncTaskEntity(3L, "p2")));
        when(repository.documents(List.of("p1", "p2"))).thenReturn(List.of(
                document("p1", false), document("p2", true)));
        when(port.write(anyList())).thenAnswer((InvocationOnMock invocation) -> {
            List<?> commands = invocation.getArgument(0);
            assertEquals(3, commands.size());
            return List.of(new PostSearchSyncResultVO(1L, true, ""),
                    new PostSearchSyncResultVO(2L, false, "ES 字段类型不匹配"),
                    new PostSearchSyncResultVO(3L, true, ""));
        });

        new PostSearchSyncServiceImpl(repository, port).syncPendingTasks();

        verify(repository).finish(new PostSearchSyncResultVO(1L, true, ""));
        verify(repository).finish(new PostSearchSyncResultVO(2L, false, "ES 字段类型不匹配"));
        verify(repository).finish(new PostSearchSyncResultVO(3L, true, ""));
        verify(port, times(1)).write(anyList());
    }

    @Test
    void doesNotCallEsWithoutPendingTasks() {
        IPostSearchSyncRepository repository = mock(IPostSearchSyncRepository.class);
        IPostSearchPort port = mock(IPostSearchPort.class);
        when(repository.pending(200)).thenReturn(List.of());
        new PostSearchSyncServiceImpl(repository, port).syncPendingTasks();
        verifyNoInteractions(port);
        verify(repository, never()).documents(anyList());
    }

    @Test
    void marksMissingPostFailedWithoutSendingAnEmptyBulk() {
        IPostSearchSyncRepository repository = mock(IPostSearchSyncRepository.class);
        IPostSearchPort port = mock(IPostSearchPort.class);
        when(repository.pending(200)).thenReturn(List.of(new PostSearchSyncTaskEntity(1L, "missing")));
        when(repository.documents(List.of("missing"))).thenReturn(List.of());
        new PostSearchSyncServiceImpl(repository, port).syncPendingTasks();
        verify(repository).finish(new PostSearchSyncResultVO(1L, false, "帖子数据不存在"));
        verifyNoInteractions(port);
    }

    @Test
    void runsSynchronouslyThreeSecondsAfterPreviousInvocation() throws Exception {
        Scheduled scheduled = PostSearchSyncJob.class.getMethod("syncPendingTasks").getAnnotation(Scheduled.class);
        assertEquals(3000, scheduled.fixedDelay());
        assertEquals(-1, scheduled.fixedRate());
    }

    private static PostSearchDocumentEntity document(String id, boolean removed) {
        return new PostSearchDocumentEntity(id, "校园测试", "life", false, 0L,
                Instant.parse("2026-11-27T00:00:00Z"), removed, "u1");
    }
}
