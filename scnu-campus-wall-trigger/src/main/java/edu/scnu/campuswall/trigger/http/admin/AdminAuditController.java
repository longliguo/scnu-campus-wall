package edu.scnu.campuswall.trigger.http.admin;

import edu.scnu.campuswall.api.dto.admin.NumberedPageResponseDTO;
import edu.scnu.campuswall.api.dto.admin.AuditDecisionRequestDTO;
import edu.scnu.campuswall.api.dto.user.AuditRecordDTO;
import edu.scnu.campuswall.cases.audit.IContentAuditCase;
import edu.scnu.campuswall.domain.admin.service.IAdminAccountService;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.post.model.entity.MediaEntity;
import edu.scnu.campuswall.domain.post.service.IMediaService;
import edu.scnu.campuswall.trigger.http.mapper.AuditHttpMapper;
import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.NumberedPageVO;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/v1/audits")
public class AdminAuditController {
    private final IContentAuditCase audits;
    private final IAdminAccountService admins;
    private final IMediaService media;
    public AdminAuditController(IContentAuditCase audits, IAdminAccountService admins, IMediaService media) {
        this.audits = audits;
        this.admins = admins;
        this.media = media;
    }
    @GetMapping("/pages")
    public NumberedPageResponseDTO<AuditRecordDTO> list(@AuthenticationPrincipal AdminPrincipal admin,
            @RequestParam(defaultValue = "PENDING") String status,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        NumberedPageVO<AuditEntity> result = audits.pending(admin.id(), status, page, size);
        return new NumberedPageResponseDTO<>(result.items().stream().map((AuditEntity item) -> AuditHttpMapper.record(item, true)).toList(), result.total());
    }
    @PostMapping("/{id}/decision")
    public void decision(@AuthenticationPrincipal AdminPrincipal admin, @PathVariable String id,
            @RequestBody AuditDecisionRequestDTO request) {
        if (request.approved() == null) throw BusinessException.invalid("请选择审核结果");
        audits.review(admin.id(), id, request.approved(), request.reason());
    }
    @GetMapping("/media/{id}")
    public ResponseEntity<byte[]> image(@AuthenticationPrincipal AdminPrincipal admin, @PathVariable String id) {
        admins.requireAdmin(admin.id());
        MediaEntity image = media.get(id);
        return ResponseEntity.ok().header("X-Content-Type-Options", "nosniff").header("Cache-Control", "private, no-store")
                .contentType(MediaType.parseMediaType(image.type())).body(image.bytes());
    }
}
