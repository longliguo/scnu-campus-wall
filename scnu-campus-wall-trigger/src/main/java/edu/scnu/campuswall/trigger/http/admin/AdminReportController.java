package edu.scnu.campuswall.trigger.http.admin;

import edu.scnu.campuswall.api.dto.admin.AdminModerationDTO.ReportResponseDTO;
import edu.scnu.campuswall.api.dto.admin.AdminModerationDTO.ReportRequestDTO;
import edu.scnu.campuswall.api.dto.PageResponseDTO;
import edu.scnu.campuswall.domain.post.model.entity.ReportEntity;
import edu.scnu.campuswall.domain.post.service.IReportModerationService;
import edu.scnu.campuswall.trigger.http.mapper.MediaHttpMapper;
import edu.scnu.campuswall.trigger.http.mapper.PageCursorHttpMapper;
import edu.scnu.campuswall.types.paging.PageVO;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/admin/v1/reports")
public class AdminReportController {
    private final IReportModerationService reports;
    public AdminReportController(IReportModerationService reports) { this.reports = reports; }
    @GetMapping
    public PageResponseDTO<ReportResponseDTO> list(@AuthenticationPrincipal AdminPrincipal admin,
            @RequestParam(required = false) String status, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String cursor) {
        PageVO<ReportEntity> page = reports.listReports(admin.id(), status, size, PageCursorHttpMapper.parse(cursor));
        return new PageResponseDTO<>(page.items().stream().map((ReportEntity item) -> new ReportResponseDTO(
                item.id(), item.postId(), item.reporterId(), item.type(), item.reason(), MediaHttpMapper.urls(item.images()),
                item.status(), item.processedBy(), item.processedAt(), item.processingReason(), item.createdAt())).toList(),
                page.hasMore(), PageCursorHttpMapper.encode(page.nextCursor()));
    }
    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void process(@AuthenticationPrincipal AdminPrincipal admin, @PathVariable String id, @RequestBody ReportRequestDTO request) {
        reports.process(admin.id(), id, request.status(), request.reason());
    }
    @GetMapping("/pages")
    public edu.scnu.campuswall.api.dto.admin.NumberedPageResponseDTO<ReportResponseDTO> listPage(@AuthenticationPrincipal AdminPrincipal admin,
            @RequestParam(required = false) String status, @RequestParam(defaultValue = "20") int size,
            @RequestParam(name = "page", defaultValue = "1") int pageNumber) {
        edu.scnu.campuswall.types.paging.NumberedPageVO<ReportEntity> page = reports.listReportsPage(admin.id(), status, size, pageNumber);
        return new edu.scnu.campuswall.api.dto.admin.NumberedPageResponseDTO<>(page.items().stream().map((ReportEntity item) -> new ReportResponseDTO(
                item.id(), item.postId(), item.reporterId(), item.type(), item.reason(), MediaHttpMapper.urls(item.images()),
                item.status(), item.processedBy(), item.processedAt(), item.processingReason(), item.createdAt())).toList(),
                page.total());
    }
}
