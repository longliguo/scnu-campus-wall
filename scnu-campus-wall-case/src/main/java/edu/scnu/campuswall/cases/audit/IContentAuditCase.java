package edu.scnu.campuswall.cases.audit;

import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.types.paging.NumberedPageVO;
import java.util.List;

public interface IContentAuditCase {
    AuditEntity submit(String user, String scene, String text, List<String> images, String category,
                       String contactType, String contactAccount, String postId, String parentId);
    void review(String admin, String id, boolean approved, String reason);
    NumberedPageVO<AuditEntity> pending(String admin, String status, int page, int size);
}
