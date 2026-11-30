package edu.scnu.campuswall.trigger.http;

import edu.scnu.campuswall.domain.post.service.IPostRemovalService;

import edu.scnu.campuswall.trigger.http.mapper.MediaHttpMapper;

import edu.scnu.campuswall.trigger.http.mapper.PostResponseMapper;

import edu.scnu.campuswall.api.dto.MediaUploadResponseDTO;
import edu.scnu.campuswall.api.dto.PageResponseDTO;
import edu.scnu.campuswall.api.dto.PostDTO.PostCategoryResponseDTO;
import edu.scnu.campuswall.api.dto.PostDTO.PostResponseDTO;
import edu.scnu.campuswall.api.dto.PostDTO.PublishPostRequestDTO;
import edu.scnu.campuswall.trigger.http.mapper.PageCursorHttpMapper;
import edu.scnu.campuswall.cases.community.IPostViewCase;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;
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
    private final IPostRemovalService removal;
    private final IPostService posts;
    private final IMediaService media;
    private final PostResponseMapper mapper;

    private final BearerTokenHttpResolver session;

    private final IPostViewCase views;

    public PostController(IPostService posts, IMediaService media, PostResponseMapper mapper, BearerTokenHttpResolver session, IPostViewCase views, IPostRemovalService removal) {
        this.removal = removal;
        this.views = views;
        this.session = session;
        this.posts = posts;
        this.media = media;
        this.mapper = mapper;
    }

    @GetMapping("/categories")
    public List<PostCategoryResponseDTO> categories() {
        return removal.activeCategories().stream().map(CategoryEnumVO::of)
                .map((CategoryEnumVO item) -> new PostCategoryResponseDTO(item.code(), item.label())).toList();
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
    public PostResponseDTO publish(@RequestHeader(name = "Authorization", required = false) String authorization,
                           @RequestBody PublishPostRequestDTO request) {
        String user = session.requireUser(authorization);
        PostAggregate post = posts.publish(user, request.category(), request.content(), MediaHttpMapper.ids(request.images()),
                request.contactType(), request.contactAccount());
        return mapper.dto(views.detail(post, user, true));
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
    public ResponseEntity<byte[]> image(@PathVariable String id) {
        MediaEntity image = media.get(id);
        return ResponseEntity.ok().header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(image.type())).body(image.bytes());
    }

    private String viewer(String authorization) {
        return authorization == null ? null : session.requireUser(authorization);
    }
}
