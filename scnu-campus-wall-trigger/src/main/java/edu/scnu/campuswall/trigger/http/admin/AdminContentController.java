package edu.scnu.campuswall.trigger.http.admin;

import edu.scnu.campuswall.api.dto.admin.AdminModerationDTO.ContentResponseDTO;
import edu.scnu.campuswall.api.dto.PageResponseDTO;
import edu.scnu.campuswall.cases.community.IAdminContentRemovalCase;
import edu.scnu.campuswall.domain.post.model.entity.ModerationContentEntity;
import edu.scnu.campuswall.domain.post.service.IContentModerationService;
import edu.scnu.campuswall.trigger.http.mapper.MediaHttpMapper;
import edu.scnu.campuswall.trigger.http.mapper.PageCursorHttpMapper;
import edu.scnu.campuswall.types.paging.PageVO;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/admin/v1")
public class AdminContentController {
    private final IContentModerationService content;
    private final IAdminContentRemovalCase removal;
    public AdminContentController(IContentModerationService content, IAdminContentRemovalCase removal) {
        this.content = content;
        this.removal = removal;
    }
    @GetMapping("/posts")
    public PageResponseDTO<ContentResponseDTO> posts(@AuthenticationPrincipal AdminPrincipal admin,
            @RequestParam(defaultValue = "") String keyword, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String cursor) {
        return page(content.listPosts(admin.id(), keyword, size, PageCursorHttpMapper.parse(cursor)));
    }
    @GetMapping("/comments")
    public PageResponseDTO<ContentResponseDTO> comments(@AuthenticationPrincipal AdminPrincipal admin,
            @RequestParam(defaultValue = "") String keyword, @RequestParam(required = false) String postId,
            @RequestParam(defaultValue = "20") int size, @RequestParam(required = false) String cursor) {
        return page(content.listComments(admin.id(), keyword, postId, size, PageCursorHttpMapper.parse(cursor)));
    }
    @DeleteMapping("/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removePost(@AuthenticationPrincipal AdminPrincipal admin, @PathVariable String id) {
        removal.removePost(admin.id(), id);
    }
    @DeleteMapping("/posts/{postId}/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeComment(@AuthenticationPrincipal AdminPrincipal admin, @PathVariable String postId, @PathVariable String id) {
        removal.removeComment(admin.id(), postId, id);
    }
    private PageResponseDTO<ContentResponseDTO> page(PageVO<ModerationContentEntity> page) {
        return new PageResponseDTO<>(page.items().stream().map((ModerationContentEntity item) ->
                new ContentResponseDTO(item.id(), item.postId(), item.authorId(), item.content(),
                        MediaHttpMapper.urls(item.images()), item.createdAt())).toList(), page.hasMore(), PageCursorHttpMapper.encode(page.nextCursor()));
    }
    private edu.scnu.campuswall.api.dto.admin.NumberedPageResponseDTO<ContentResponseDTO> numberedPage(edu.scnu.campuswall.types.paging.NumberedPageVO<ModerationContentEntity> page) {
        return new edu.scnu.campuswall.api.dto.admin.NumberedPageResponseDTO<>(page.items().stream().map((ModerationContentEntity item) ->
                new ContentResponseDTO(item.id(), item.postId(), item.authorId(), item.content(),
                        MediaHttpMapper.urls(item.images()), item.createdAt())).toList(), page.total());
    }
    @GetMapping("/posts/pages")
    public edu.scnu.campuswall.api.dto.admin.NumberedPageResponseDTO<ContentResponseDTO> postsPage(@AuthenticationPrincipal AdminPrincipal admin,
            @RequestParam(defaultValue = "") String keyword, @RequestParam(defaultValue = "20") int size,
            @RequestParam(name = "page", defaultValue = "1") int pageNumber) {
        return numberedPage(content.listPostsPage(admin.id(), keyword, size, pageNumber));
    }
    @GetMapping("/comments/pages")
    public edu.scnu.campuswall.api.dto.admin.NumberedPageResponseDTO<ContentResponseDTO> commentsPage(@AuthenticationPrincipal AdminPrincipal admin,
            @RequestParam(defaultValue = "") String keyword, @RequestParam(required = false) String postId,
            @RequestParam(defaultValue = "20") int size, @RequestParam(name = "page", defaultValue = "1") int pageNumber) {
        return numberedPage(content.listCommentsPage(admin.id(), keyword, postId, size, pageNumber));
    }
}
