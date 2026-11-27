package edu.scnu.campuswall.trigger.http;

import edu.scnu.campuswall.api.dto.PageResponseDTO;
import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.api.dto.PostDTO;
import edu.scnu.campuswall.api.dto.PostDTO.*;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;
import edu.scnu.campuswall.domain.post.service.MediaService;
import edu.scnu.campuswall.domain.post.service.PostService;
import edu.scnu.campuswall.domain.profile.service.ProfileService;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.entity.MediaEntity;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

@RestController
@Profile({"local", "test-memory"})
@RequestMapping("/api/v1")
public class PostController {
    private final PostService posts;
    private final MediaService media;
    private final ProfileService profiles;
    private final PostResponseMapper mapper;

    public PostController(PostService posts, MediaService media, ProfileService profiles, PostResponseMapper mapper) {
        this.posts = posts;
        this.media = media;
        this.profiles = profiles;
        this.mapper = mapper;
    }

    @GetMapping("/categories")
    public List<CategoryDTO> categories() {
        return Arrays.stream(CategoryEnumVO.values()).filter(CategoryEnumVO::publishable)
                .map(item -> new CategoryDTO(item.code(), item.label())).toList();
    }

    @GetMapping("/posts")
    public PageResponseDTO<PostDTO> list(@RequestHeader(name = "Authorization", required = false) String authorization,
                                        @RequestParam(required = false) String category,
                                        @RequestParam(required = false) String q,
                                        @RequestParam(required = false) String cursor,
                                        @RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        return mapper.page(posts.list(category, q, null, page, size, PageCursor.parse(cursor)), viewer(authorization));
    }

    @GetMapping("/posts/hot")
    public PageResponseDTO<PostDTO> hot(@RequestHeader(name = "Authorization", required = false) String authorization,
                                       @RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "10") int size) {
        return mapper.page(posts.hot(page, size), viewer(authorization));
    }

    @GetMapping("/me/posts")
    public PageResponseDTO<PostDTO> mine(@RequestHeader(name = "Authorization", required = false) String authorization,
                                       @RequestParam(required = false) String cursor,
                                        @RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        String user = profiles.requireUser(authorization);
        return mapper.page(posts.list(null, null, user, page, size, PageCursor.parse(cursor)), user);
    }

    @PostMapping("/posts")
    @ResponseStatus(HttpStatus.CREATED)
    public PostDTO publish(@RequestHeader(name = "Authorization", required = false) String authorization,
                           @RequestBody PublishRequestDTO request) {
        String user = profiles.requireUser(authorization);
        PostAggregate post = posts.publish(user, request.category(), request.content(), request.images(),
                request.contactType(), request.contactAccount());
        return mapper.dto(post, user, true);
    }

    @GetMapping("/posts/{id}")
    public PostDTO detail(@PathVariable String id,
                          @RequestHeader(name = "Authorization", required = false) String authorization) {
        String viewer = viewer(authorization);
        return mapper.dto(posts.view(id), viewer, true);
    }

    @GetMapping("/posts/{id}/report-target")
    public PostDTO reportTarget(@PathVariable String id,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        String user = profiles.requireUser(authorization);
        return mapper.dto(posts.get(id), user, false);
    }

    @PostMapping(path = "/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MediaResponseDTO upload(@RequestHeader(name = "Authorization", required = false) String authorization,
                                   @RequestParam("file") MultipartFile file) throws IOException {
        return new MediaResponseDTO(media.upload(profiles.requireUser(authorization), file.getBytes()));
    }

    @GetMapping("/media/{id}")
    public ResponseEntity<byte[]> image(@PathVariable String id) {
        MediaEntity image = media.get(id);
        return ResponseEntity.ok().header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(image.type())).body(image.bytes());
    }

    private String viewer(String authorization) {
        return authorization == null ? null : profiles.requireUser(authorization);
    }
}
