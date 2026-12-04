package edu.scnu.campuswall.trigger.http.user;

import edu.scnu.campuswall.domain.post.service.ICategoryService;
import edu.scnu.campuswall.domain.post.model.entity.CategoryEntity;

import edu.scnu.campuswall.trigger.http.mapper.MediaHttpMapper;

import edu.scnu.campuswall.trigger.http.user.mapper.PostResponseMapper;

import edu.scnu.campuswall.api.dto.user.MediaUploadResponseDTO;
import edu.scnu.campuswall.api.dto.PageResponseDTO;
import edu.scnu.campuswall.api.dto.user.PostDTO.PostCategoryResponseDTO;
import edu.scnu.campuswall.api.dto.user.PostDTO.PostResponseDTO;
import edu.scnu.campuswall.api.dto.user.PostDTO.PublishPostRequestDTO;
import edu.scnu.campuswall.trigger.http.mapper.PageCursorHttpMapper;
import edu.scnu.campuswall.cases.community.IPostViewCase;
import edu.scnu.campuswall.domain.post.service.IMediaService;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.entity.MediaEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class PostController {
    private final edu.scnu.campuswall.cases.audit.IContentAuditCase audits;
    private final edu.scnu.campuswall.domain.audit.service.IAuditService auditRules;
    private final ICategoryService categories;
    private final IPostService posts;
    private final IMediaService media;
    private final PostResponseMapper mapper;

    private final BearerTokenHttpResolver session;

    private final IPostViewCase views;

    public PostController(IPostService posts, IMediaService media, PostResponseMapper mapper, BearerTokenHttpResolver session, IPostViewCase views, ICategoryService categories, edu.scnu.campuswall.cases.audit.IContentAuditCase audits, edu.scnu.campuswall.domain.audit.service.IAuditService auditRules) {
        this.audits = audits;
        this.auditRules = auditRules;
        this.categories = categories;
        this.views = views;
        this.session = session;
        this.posts = posts;
        this.media = media;
        this.mapper = mapper;
    }

    @GetMapping("/categories")
    public List<PostCategoryResponseDTO> categories() {
        return categories.list().stream()
                .map((CategoryEntity item) -> new PostCategoryResponseDTO(item.code(), item.label(), item.publishable())).toList();
    }

    @GetMapping("/posts")
    public PageResponseDTO<PostResponseDTO> list(@RequestHeader(name = "Authorization", required = false) String authorization,
                                        @RequestParam(required = false) String category,
                                        @RequestParam(required = false) String q,
                                        @RequestParam(required = false) String cursor,
                                        @RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        String viewer = viewer(authorization);
        return mapper.page(views.page(posts.list(category, q, null, page, size, PageCursorHttpMapper.parse(cursor)), viewer));
    }

    @GetMapping("/posts/hot")
    public PageResponseDTO<PostResponseDTO> hot(@RequestHeader(name = "Authorization", required = false) String authorization,
                                       @RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "10") int size) {
        String viewer = viewer(authorization);
        return mapper.page(views.page(posts.hot(page, size), viewer));
    }

    @GetMapping("/me/posts")
    public PageResponseDTO<PostResponseDTO> mine(@RequestHeader(name = "Authorization", required = false) String authorization,
                                       @RequestParam(required = false) String cursor,
                                        @RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        String user = session.requireUser(authorization);
        return mapper.page(views.page(posts.list(null, null, user, page, size, PageCursorHttpMapper.parse(cursor)), user));
    }

    @PostMapping("/posts")
    @ResponseStatus(HttpStatus.CREATED)
    public edu.scnu.campuswall.api.dto.user.AuditReceiptDTO publish(@RequestHeader(name = "Authorization", required = false) String authorization,
                           @RequestBody PublishPostRequestDTO request) {
        String user = session.requireUser(authorization);
        return edu.scnu.campuswall.trigger.http.mapper.AuditHttpMapper.receipt(audits.submit(user, "POST", request.content(),
                MediaHttpMapper.ids(request.images()), request.category(), request.contactType(), request.contactAccount(), "", ""));
    }

    @GetMapping("/posts/{id}")
    public PostResponseDTO detail(@PathVariable String id,
                          @RequestHeader(name = "Authorization", required = false) String authorization) {
        String viewer = viewer(authorization);
        return mapper.dto(views.detail(posts.view(id), viewer, true));
    }

    @GetMapping("/posts/{id}/report-target")
    public PostResponseDTO reportTarget(@PathVariable String id,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        String user = session.requireUser(authorization);
        return mapper.dto(views.detail(posts.get(id), user, false));
    }

    @PostMapping(path = "/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MediaUploadResponseDTO upload(@RequestHeader(name = "Authorization", required = false) String authorization,
                                   @RequestParam("file") MultipartFile file) throws IOException {
        return new MediaUploadResponseDTO(MediaHttpMapper.url(media.upload(session.requireUser(authorization), MediaHttpMapper.upload(file.getBytes()))));
    }

    @GetMapping("/media/{id}")
    public ResponseEntity<byte[]> image(@PathVariable String id,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        if (!auditRules.isPublicMedia(id)) media.requireOwner(id, session.requireUser(authorization));
        MediaEntity image = media.get(id);
        return ResponseEntity.ok().header("X-Content-Type-Options", "nosniff").header("Cache-Control", "private, no-store")
                .contentType(MediaType.parseMediaType(image.type())).body(image.bytes());
    }

    private String viewer(String authorization) {
        return authorization == null ? null : session.requireUser(authorization);
    }
}
