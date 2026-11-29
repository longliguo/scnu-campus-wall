package edu.scnu.campuswall.test;

import edu.scnu.campuswall.infrastructure.adapter.repository.LocalInteractionRepository;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentThreadVO;
import edu.scnu.campuswall.types.paging.PageVO;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ReplyPaginationTest {
    @Test
    void previewsAreLimitedIndependentlyForEachThread() {
        LocalInteractionRepository repository = populated();
        PageVO<CommentThreadVO> result = repository.commentThreads("post", false, 1, 20, null);
        assertEquals(2, result.items().size());
        for (CommentThreadVO thread : result.items()) {
            assertEquals(3, thread.replies().size());
            assertEquals(List.of(thread.root().id() + "-0", thread.root().id() + "-1", thread.root().id() + "-2"),
                    thread.replies().stream().map(CommentEntity::id).toList());
        }
    }

    @Test
    void cursorContinuesAfterPreviewAtEqualTimestampsAndEndsCleanly() {
        LocalInteractionRepository repository = populated();
        CommentThreadVO thread = repository.commentThreads("post", false, 1, 20, null).items().get(0);
        assertTrue(thread.repliesHasMore());
        PageVO<CommentEntity> next = repository.replies("post", thread.root().id(), 2, thread.repliesNextCursor());
        assertEquals(List.of(thread.root().id() + "-3", thread.root().id() + "-4"),
                next.items().stream().map(CommentEntity::id).toList());
        assertTrue(next.hasMore());
        PageVO<CommentEntity> last = repository.replies("post", thread.root().id(), 2, next.nextCursor());
        assertEquals(List.of(thread.root().id() + "-5"), last.items().stream().map(CommentEntity::id).toList());
        assertFalse(last.hasMore());
        assertNull(last.nextCursor());
        assertTrue(repository.replies("other-post", thread.root().id(), 2, null).items().isEmpty());
    }

    @Test
    void domainRejectsForeignPostsNonRootsAndUnboundedPageSizes() {
        LocalInteractionRepository repository = populated();
        edu.scnu.campuswall.domain.post.service.IInteractionService service =
                new edu.scnu.campuswall.domain.post.service.impl.InteractionServiceImpl(repository,
                        org.mockito.Mockito.mock(edu.scnu.campuswall.domain.post.service.IMediaService.class));
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> service.replies("other-post", "root-a", 20, null));
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> service.replies("post", "root-a-0", 20, null));
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> service.replies("post", "root-a", 101, null));
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> service.replies("post", "root-a", 0, null));
    }

    @Test
    void mysqlPreviewAndPaginationStayBoundedAndUseStableAscendingCursor() throws Exception {
        org.apache.ibatis.session.Configuration configuration = new org.apache.ibatis.session.Configuration();
        String resource = "mybatis/mapper/InteractionMapper.xml";
        try (java.io.InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(input);
            new org.apache.ibatis.builder.xml.XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        String namespace = edu.scnu.campuswall.infrastructure.dao.IInteractionDao.class.getName();
        String preview = configuration.getMappedStatement(namespace + ".listReplyPreviewsByRootIds")
                .getBoundSql(java.util.Map.of("postId", "post", "rootIds", List.of("root-a", "root-b"))).getSql();
        assertTrue(preview.contains("PARTITION BY r.root_comment_id ORDER BY r.create_time, r.id"));
        assertTrue(preview.contains("ranked.reply_position <= ?"));
        edu.scnu.campuswall.types.paging.PagePositionVO cursor = new edu.scnu.campuswall.types.paging.PagePositionVO(
                0, 0, Instant.parse("2026-11-29T00:00:00Z"), "root-a-2");
        org.apache.ibatis.mapping.BoundSql query = configuration.getMappedStatement(namespace + ".listRepliesByRootId")
                .getBoundSql(java.util.Map.of("postId", "post", "rootId", "root-a", "limit", 21, "cursor", cursor));
        assertTrue(query.getSql().contains("c.create_time > ?"));
        assertTrue(query.getSql().contains("c.id > ?"));
        assertTrue(query.getSql().contains("ORDER BY c.create_time, c.id LIMIT ?"));
        assertEquals(6, query.getParameterMappings().size());
    }

    private LocalInteractionRepository populated() {
        LocalInteractionRepository repository = new LocalInteractionRepository();
        Instant time = Instant.parse("2026-11-29T00:00:00Z");
        for (String root : List.of("root-a", "root-b")) {
            repository.insertComment(new CommentEntity(root, "post", "actor", null, null, "root", List.of(), time));
            for (int index = 0; index < 6; index++) {
                repository.insertComment(new CommentEntity(root + "-" + index, "post", "actor", root, root, "reply", List.of(), time));
            }
        }
        return repository;
    }
}
