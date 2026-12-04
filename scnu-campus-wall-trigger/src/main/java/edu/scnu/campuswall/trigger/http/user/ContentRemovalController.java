package edu.scnu.campuswall.trigger.http.user;

import edu.scnu.campuswall.cases.community.IContentRemovalCase;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class ContentRemovalController {
    private final IContentRemovalCase removal;
    private final BearerTokenHttpResolver session;
    public ContentRemovalController(IContentRemovalCase removal, BearerTokenHttpResolver session) {
        this.removal = removal;
        this.session = session;
    }
    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeUser(@RequestHeader(name = "Authorization", required = false) String authorization) {
        removal.removeUser(session.requireUser(authorization));
    }
    @DeleteMapping("/posts/{postId}/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeComment(@PathVariable String postId, @PathVariable String commentId,
                              @RequestHeader(name = "Authorization", required = false) String authorization) {
        removal.removeComment(postId, commentId, session.requireUser(authorization));
    }
}
