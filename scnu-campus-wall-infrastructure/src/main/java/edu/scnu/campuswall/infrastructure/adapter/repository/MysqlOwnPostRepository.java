package edu.scnu.campuswall.infrastructure.adapter.repository;

import com.alibaba.fastjson.JSON;
import edu.scnu.campuswall.domain.post.adapter.repository.IOwnPostRepository;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryVO;
import edu.scnu.campuswall.domain.post.model.valobj.OwnPostRecordVO;
import edu.scnu.campuswall.infrastructure.dao.IAuditDao;
import edu.scnu.campuswall.infrastructure.dao.IPostDao;
import edu.scnu.campuswall.infrastructure.dao.po.AuditPO;
import edu.scnu.campuswall.infrastructure.dao.po.PostCategoryPO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.types.paging.Pagination;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Repository;

@Repository
public class MysqlOwnPostRepository implements IOwnPostRepository {
    private final IAuditDao audits;
    private final IPostDao posts;
    private final MysqlPostRepository published;
    public MysqlOwnPostRepository(IAuditDao audits, IPostDao posts, MysqlPostRepository published) {
        this.audits = audits;
        this.posts = posts;
        this.published = published;
    }
    public PageVO<OwnPostRecordVO> list(String user, int page, int size) {
        List<String> keys = audits.listOwnPostKeys(user, Pagination.offset(page, size), size + 1);
        boolean more = keys.size() > size;
        keys = keys.subList(0, Math.min(size, keys.size()));
        List<String> postIds = keys.stream().filter((String key) -> key.startsWith("post:")).map((String key) -> key.substring(5)).toList();
        Map<String, OwnPostRecordVO> values = new HashMap<String, OwnPostRecordVO>();
        for (PostAggregate post : published.listVisible(postIds, null, user)) values.put("post:"+post.id(), new OwnPostRecordVO(post, "APPROVED", ""));
        List<String> auditIds = keys.stream().filter((String key) -> key.startsWith("audit:")).map((String key) -> key.substring(6)).toList();
        if (!auditIds.isEmpty()) {
            List<AuditPO> rows = audits.listAuditsByIds(auditIds);
            Map<String, CategoryVO> categories = new HashMap<String, CategoryVO>();
            List<String> codes = rows.stream().map((AuditPO row) -> JSON.parseArray(row.getPayload(), String.class).get(0)).distinct().toList();
            for (PostCategoryPO category : posts.listCategoriesByCodes(codes)) categories.put(category.getCode(), new CategoryVO(category.getCode(), category.getLabel(), category.getPublishable()));
            for (AuditPO row : rows) {
                String code = JSON.parseArray(row.getPayload(), String.class).get(0);
                categories.putIfAbsent(code, new CategoryVO(code, code, false));
                PostAggregate post = new PostAggregate(row.getResourceId() == null ? row.getId() : row.getResourceId(), user, categories.get(code), row.getText(), JSON.parseArray(row.getImagesJson(), String.class), "", "", false, 0, row.getCreateTime(), 0, false);
                values.put("audit:"+row.getId(), new OwnPostRecordVO(post, row.getStatus(), row.getReason()));
            }
        }
        return new PageVO<>(keys.stream().map(values::get).filter(Objects::nonNull).toList(), more);
    }
}
