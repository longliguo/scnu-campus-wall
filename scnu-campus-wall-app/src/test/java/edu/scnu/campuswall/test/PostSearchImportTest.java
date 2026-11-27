package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.post.adapter.port.IPostSearchPort;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostSearchSyncRepository;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchDocumentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchSyncResultVO;
import edu.scnu.campuswall.domain.post.service.impl.PostSearchImportServiceImpl;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchImportPageVO;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class PostSearchImportTest {
    @Test
    void importsOneBoundedPageWithoutChangingTaskStates() {
        IPostSearchSyncRepository repository = mock(IPostSearchSyncRepository.class);
        IPostSearchPort search = mock(IPostSearchPort.class);
        PostSearchDocumentEntity document = new PostSearchDocumentEntity("p1", "校园测试", "life", false, 0L,
                Instant.parse("2026-11-27T00:00:00Z"), false, "u1");
        when(repository.scan(null, "upper", 1000)).thenReturn(List.of(document));
        when(search.write(anyList())).thenReturn(List.of(new PostSearchSyncResultVO(1L, true, "")));
        PostSearchImportPageVO result = new PostSearchImportServiceImpl(repository, search).importPage(null, "upper");
        assertEquals("p1", result.lastPostId());
        assertEquals(1, result.count());
        verify(repository, never()).finish(any());
    }

    @Test
    void doesNotAdvanceCheckpointWhenBulkContainsFailure() {
        IPostSearchSyncRepository repository = mock(IPostSearchSyncRepository.class);
        IPostSearchPort search = mock(IPostSearchPort.class);
        when(repository.scan(null, "upper", 1000)).thenReturn(List.of(new PostSearchDocumentEntity(
                "p1", "校园测试", "life", false, 0L, Instant.now(), false, "u1")));
        when(search.write(anyList())).thenReturn(List.of(new PostSearchSyncResultVO(1L, false, "ES 请求被限流")));
        assertThrows(IllegalStateException.class,
                () -> new PostSearchImportServiceImpl(repository, search).importPage(null, "upper"));
        verify(repository, never()).finish(any());
    }
}
