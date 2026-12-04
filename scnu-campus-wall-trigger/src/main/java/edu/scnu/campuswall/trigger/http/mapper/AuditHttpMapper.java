package edu.scnu.campuswall.trigger.http.mapper;

import com.alibaba.fastjson.JSON;
import edu.scnu.campuswall.api.dto.user.AuditReceiptDTO;
import edu.scnu.campuswall.api.dto.user.AuditRecordDTO;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import java.util.List;

public final class AuditHttpMapper {
    private AuditHttpMapper() {}
    public static AuditReceiptDTO receipt(AuditEntity audit) {
        return new AuditReceiptDTO(audit.id(), audit.status(), audit.reason(), audit.resourceId());
    }
    public static AuditRecordDTO record(AuditEntity audit, boolean admin) {
        List<String> images = JSON.parseArray(audit.imagesJson(), String.class).stream()
                .map((String id) -> admin ? "/api/admin/v1/audits/media/" + id : MediaHttpMapper.url(id)).toList();
        return new AuditRecordDTO(audit.id(), audit.scene(), audit.authorId(), audit.text(), images,
                audit.status(), audit.reason(), audit.resourceId(), audit.createTime(), audit.source());
    }
}
