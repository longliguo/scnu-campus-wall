package edu.scnu.campuswall.test.support;

import com.alibaba.fastjson.JSON;
import edu.scnu.campuswall.domain.post.adapter.repository.IOwnPostRepository;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryVO;
import edu.scnu.campuswall.domain.post.model.valobj.OwnPostRecordVO;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalPostRepository;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.types.paging.Pagination;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
final class MemoryOwnPostRepository implements IOwnPostRepository {
    private final LocalPostRepository posts;
    private final MemoryAuditRepository audits;
    MemoryOwnPostRepository(LocalPostRepository posts, MemoryAuditRepository audits) {
        this.posts = posts;
        this.audits = audits;
    }
    public PageVO<OwnPostRecordVO> list(String user, int page, int size) {
        List<OwnPostRecordVO> rows = new ArrayList<OwnPostRecordVO>();
        posts.matching(null, "", user).forEach((PostAggregate post) -> rows.add(new OwnPostRecordVO(post, "APPROVED", "")));
        for (AuditEntity audit:audits.listByAuthorAndStatus(user, null, 0, Integer.MAX_VALUE)) {
            if (!"POST".equals(audit.scene()) || "APPROVED".equals(audit.status())) continue;
            if (audit.resourceId() != null && posts.find(audit.resourceId()).filter((PostAggregate post) -> !post.removed()).isEmpty()) continue;
            String category = JSON.parseArray(audit.payload(), String.class).get(0);
            rows.add(new OwnPostRecordVO(new PostAggregate(audit.resourceId() == null ? audit.id() : audit.resourceId(), user, new CategoryVO(category, category, true), audit.text(), JSON.parseArray(audit.imagesJson(), String.class), "", "", false, 0, audit.createTime(), 0, false), audit.status(), audit.reason()));
        }
        List<OwnPostRecordVO> ordered = rows.stream().sorted(Comparator.comparing((OwnPostRecordVO row) -> row.post().createdAt()).reversed().thenComparing((OwnPostRecordVO row) -> ("APPROVED".equals(row.status())?"post:":"audit:")+row.post().id(), Comparator.reverseOrder())).toList();
        long offset = Pagination.offset(page, size);
        return new PageVO<>(ordered.stream().skip(offset).limit(size).toList(), offset+size<ordered.size());
    }
}
