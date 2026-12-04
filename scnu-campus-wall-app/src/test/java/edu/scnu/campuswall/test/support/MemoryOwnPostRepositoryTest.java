package edu.scnu.campuswall.test.support;

import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryVO;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalInteractionRepository;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalPostRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MemoryOwnPostRepositoryTest {
    @Test
    void includesLegacyPostsExcludesDeletedAndUsesStableTieOrder() {
        LocalPostRepository posts = new LocalPostRepository(new LocalInteractionRepository());
        MemoryAuditRepository audits = new MemoryAuditRepository((String ignored) -> false);
        Instant now = Instant.parse("2026-12-03T00:00:00Z");
        CategoryVO category = new CategoryVO("life", "生活", true);
        posts.insert(new PostAggregate("legacy-a", "owner", category, "存量", List.of(), "", "", false, 0, now, 0, false));
        posts.insert(new PostAggregate("legacy-b", "owner", category, "存量", List.of(), "", "", false, 0, now, 0, false));
        posts.insert(new PostAggregate("deleted", "owner", category, "删除", List.of(), "", "", false, 0, now, 0, true));
        audits.insert(new AuditEntity("rejected", "POST", "owner", "未通过", "[]", "[\"life\"]", "REJECTED", "原因", null, 1, "hash", now, now));
        MemoryOwnPostRepository repository = new MemoryOwnPostRepository(posts, audits);
        assertEquals("legacy-b", repository.list("owner", 1, 1).items().get(0).post().id());
        assertEquals("legacy-a", repository.list("owner", 2, 1).items().get(0).post().id());
        assertEquals("rejected", repository.list("owner", 3, 1).items().get(0).post().id());
        assertFalse(repository.list("owner", 3, 1).hasMore());
    }
}
