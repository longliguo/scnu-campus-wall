package edu.scnu.campuswall.trigger.http.user;

import edu.scnu.campuswall.api.dto.PageResponseDTO;
import edu.scnu.campuswall.api.dto.user.OwnPostRecordResponseDTO;
import edu.scnu.campuswall.cases.community.IOwnPostCase;
import edu.scnu.campuswall.cases.community.model.OwnPostView;
import edu.scnu.campuswall.trigger.http.user.mapper.PostResponseMapper;
import edu.scnu.campuswall.types.paging.PageVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/post-records")
public class OwnPostController {
    private final IOwnPostCase posts;
    private final BearerTokenHttpResolver session;
    private final PostResponseMapper mapper;
    public OwnPostController(IOwnPostCase posts, BearerTokenHttpResolver session, PostResponseMapper mapper) {
        this.posts = posts;
        this.session = session;
        this.mapper = mapper;
    }
    @GetMapping
    public PageResponseDTO<OwnPostRecordResponseDTO> list(@RequestHeader(name = "Authorization", required = false) String authorization, @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        PageVO<OwnPostView> result = posts.list(session.requireUser(authorization), page, size);
        return new PageResponseDTO<>(result.items().stream().map((OwnPostView item) -> new OwnPostRecordResponseDTO(mapper.dto(item.post()), item.status(), item.reason())).toList(), result.hasMore(), null);
    }
}
