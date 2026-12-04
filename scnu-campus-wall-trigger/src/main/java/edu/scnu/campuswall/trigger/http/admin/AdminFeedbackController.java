package edu.scnu.campuswall.trigger.http.admin;

import edu.scnu.campuswall.api.dto.admin.AdminFeedbackDTO.*;
import edu.scnu.campuswall.api.dto.PageResponseDTO;
import edu.scnu.campuswall.domain.post.model.entity.FeedbackEntity;
import edu.scnu.campuswall.domain.post.service.IFeedbackModerationService;
import edu.scnu.campuswall.trigger.http.mapper.PageCursorHttpMapper;
import edu.scnu.campuswall.types.paging.PageVO;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/v1/feedback")
public class AdminFeedbackController {
    private final IFeedbackModerationService feedback;
    public AdminFeedbackController(IFeedbackModerationService feedback) { this.feedback = feedback; }

    @GetMapping
    public PageResponseDTO<FeedbackResponseDTO> list(@AuthenticationPrincipal AdminPrincipal admin,
            @RequestParam(required = false) String status, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String cursor) {
        PageVO<FeedbackEntity> page = feedback.list(admin.id(), status, size, PageCursorHttpMapper.parse(cursor));
        return new PageResponseDTO<>(page.items().stream().map((FeedbackEntity item) ->
                new FeedbackResponseDTO(item.id(), item.userId(), item.content(), item.status(), item.processedBy(),
                        item.updatedAt(), item.processingRemark(), item.createdAt())).toList(),
                page.hasMore(), PageCursorHttpMapper.encode(page.nextCursor()));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void process(@AuthenticationPrincipal AdminPrincipal admin, @PathVariable String id, @RequestBody ProcessRequestDTO request) {
        feedback.process(admin.id(), id, request.remark());
    }
    @GetMapping("/pages")
    public edu.scnu.campuswall.api.dto.admin.NumberedPageResponseDTO<FeedbackResponseDTO> listPage(@AuthenticationPrincipal AdminPrincipal admin,
            @RequestParam(required = false) String status, @RequestParam(defaultValue = "20") int size,
            @RequestParam(name = "page", defaultValue = "1") int pageNumber) {
        edu.scnu.campuswall.types.paging.NumberedPageVO<FeedbackEntity> page = feedback.listPage(admin.id(), status, size, pageNumber);
        return new edu.scnu.campuswall.api.dto.admin.NumberedPageResponseDTO<>(page.items().stream().map((FeedbackEntity item) ->
                new FeedbackResponseDTO(item.id(), item.userId(), item.content(), item.status(), item.processedBy(),
                        item.updatedAt(), item.processingRemark(), item.createdAt())).toList(),
                page.total());
    }
}
