package edu.scnu.campuswall.trigger.http;

import edu.scnu.campuswall.api.dto.InteractionDTO.*;
import edu.scnu.campuswall.api.dto.PageResponseDTO;
import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.api.dto.PostDTO;
import edu.scnu.campuswall.cases.community.IInteractionCase;
import edu.scnu.campuswall.domain.community.model.CommunityException;
import edu.scnu.campuswall.domain.notification.service.NotificationService;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.domain.post.service.InteractionService;
import edu.scnu.campuswall.domain.post.service.PostService;
import edu.scnu.campuswall.domain.profile.service.ProfileService;
import edu.scnu.campuswall.api.dto.InteractionDTO;
import edu.scnu.campuswall.domain.community.model.PageVO;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.CommentThreadVO;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@Profile({"local", "test-memory"})
@RequestMapping("/api/v1")
public class InteractionController {
    private final PostService posts;
    private final InteractionService interactions;
    private final NotificationService notifications;
    private final ProfileService profiles;
    private final IInteractionCase interactionCase;
    private final PostResponseMapper mapper;

    public InteractionController(PostService posts, InteractionService interactions, NotificationService notifications,
                                 ProfileService profiles, IInteractionCase interactionCase, PostResponseMapper mapper) {
        this.posts = posts;
        this.interactions = interactions;
        this.notifications = notifications;
        this.profiles = profiles;
        this.interactionCase = interactionCase;
        this.mapper = mapper;
    }

    @GetMapping("/posts/{id}/comments")
    public PageResponseDTO<CommentResponseDTO> comments(@PathVariable String id,
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "heat") String sort, @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        String postId = id;
        String postAuthor = posts.get(postId).authorId();
        String viewer = authorization == null ? null : profiles.requireUser(authorization);
        PageVO<CommentThreadVO> threads = interactions.list(postId, sort, page, size, PageCursor.parse(cursor));
        List<InteractionDTO.CommentResponseDTO> items =
                threads.items().stream().map(thread -> commentDTO(thread.root(), viewer, postAuthor, thread.replies().stream()
                .map(reply -> commentDTO(reply, viewer, postAuthor, List.of())).toList())).toList();
        return new PageResponseDTO<>(items, threads.hasMore(), threads.nextCursor());
    }

    @PostMapping("/posts/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponseDTO comment(@PathVariable String id,
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestBody CommentRequestDTO request) {
        String user = profiles.requireUser(authorization);
        return commentDTO(interactionCase.comment(id, user, request.parentId(),
                request.content(), request.images()), user, posts.get(id).authorId(), List.of());
    }

    @PutMapping("/posts/{id}/comments/{commentId}/like")
    public CommentReactionResponseDTO likeComment(@PathVariable String id, @PathVariable String commentId,
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestBody ToggleRequestDTO request) {
        CommentReactionVO reaction =
                interactionCase.likeComment(id, commentId, profiles.requireUser(authorization), active(request));
        return new CommentReactionResponseDTO(reaction.likes(), reaction.liked());
    }

    @DeleteMapping("/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removePost(@PathVariable String id,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        interactionCase.removePost(id, profiles.requireUser(authorization));
    }

    @PutMapping("/posts/{id}/like")
    public ReactionResponseDTO like(@PathVariable String id,
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestBody ToggleRequestDTO request) {
        return reaction(interactionCase.like(id, profiles.requireUser(authorization), active(request)));
    }

    @PutMapping("/posts/{id}/favorite")
    public ReactionResponseDTO favorite(@PathVariable String id,
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestBody ToggleRequestDTO request) {
        return reaction(interactionCase.favorite(id, profiles.requireUser(authorization), active(request)));
    }

    @GetMapping("/me/favorites")
    public PageResponseDTO<PostDTO> favorites(
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        String user = profiles.requireUser(authorization);
        return mapper.page(posts.favorites(user, page, size, PageCursor.parse(cursor)), user);
    }

    @GetMapping("/me/notifications")
    public PageResponseDTO<NotificationResponseDTO> notifications(
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "comment") String type, @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "20") int size) {
        PageVO<NotificationEntity> inbox =
                notifications.list(profiles.requireUser(authorization), type, unreadOnly, page, size, PageCursor.parse(cursor));
        List<InteractionDTO.NotificationResponseDTO> items = inbox.items().stream().map(event -> {
            ProfileEntity actor = profiles.get(event.actor());
            Optional<PostAggregate> post = posts.find(event.postId());
            String content = post.map(item -> item.content()).orElse("帖子已删除");
            String preview = content.substring(0, Math.min(60, content.length()));
            return new NotificationResponseDTO(event.id(), event.type(), actor.nickname(), actor.avatar(), event.postId(),
                    event.commentId(), preview, post.isPresent(), event.content(), event.createdAt(),
                    "verified".equals(actor.verification()));
        }).toList();
        return new PageResponseDTO<>(items, inbox.hasMore(), inbox.nextCursor());
    }

    @PutMapping("/me/notifications/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markNoticesRead(@RequestHeader(name = "Authorization", required = false) String authorization,
                                @RequestBody MarkNoticesReadRequestDTO request) {
        notifications.markRead(profiles.requireUser(authorization), request.type(), request.throughId());
    }

    @PostMapping("/reports")
    public ReportResponseDTO report(@RequestHeader(name = "Authorization", required = false) String authorization,
                                    @RequestBody ReportRequestDTO request) {
        String user = profiles.requireUser(authorization);
        String postId = request.postId();
        posts.get(postId);
        return new ReportResponseDTO(interactions.report(postId, user, request.type(), request.reason(), request.images()));
    }

    @PostMapping("/feedback")
    public void feedback(@RequestHeader(name = "Authorization", required = false) String authorization,
                         @RequestBody FeedbackRequestDTO request) {
        interactions.feedback(profiles.requireUser(authorization), request.content());
    }

    private CommentResponseDTO commentDTO(CommentEntity comment, String viewer, String postAuthor, List<CommentResponseDTO> replies) {
        ProfileEntity profile = profiles.get(comment.authorId());
        CommentReactionVO reaction = interactions.commentReaction(comment.id(), viewer);
        String replyAuthorId = comment.replyToId() != null && !comment.replyToId().equals(comment.parentId())
                ? interactions.requireComment(comment.postId(), comment.replyToId()).authorId() : null;
        ProfileEntity replyProfile = replyAuthorId == null ? null : profiles.get(replyAuthorId);
        String replyToAuthor = replyProfile == null ? null : replyProfile.nickname();
        return new CommentResponseDTO(comment.id(), comment.parentId(), profile.nickname(), profile.avatar(),
                comment.content(), comment.images(), comment.createdAt(), reaction.likes(), reaction.liked(), replies,
                postAuthor.equals(comment.authorId()), replyToAuthor, postAuthor.equals(replyAuthorId),
                "verified".equals(profile.verification()), replyProfile != null && "verified".equals(replyProfile.verification()));
    }

    private static boolean active(ToggleRequestDTO request) {
        if (request.active() == null) throw CommunityException.invalid("请选择目标互动状态");
        return request.active();
    }

    private static ReactionResponseDTO reaction(InteractionVO value) {
        return new ReactionResponseDTO(value.likes(), value.comments(), value.liked(), value.favorited());
    }
}
