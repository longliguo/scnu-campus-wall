package edu.scnu.campuswall.trigger.http;

import edu.scnu.campuswall.api.dto.CommentDTO.CommentReactionResponseDTO;
import edu.scnu.campuswall.api.dto.CommentDTO.CommentRequestDTO;
import edu.scnu.campuswall.api.dto.CommentDTO.CommentResponseDTO;
import edu.scnu.campuswall.api.dto.FeedbackRequestDTO;
import edu.scnu.campuswall.api.dto.NotificationDTO.MarkNoticesReadRequestDTO;
import edu.scnu.campuswall.api.dto.NotificationDTO.NotificationResponseDTO;
import edu.scnu.campuswall.api.dto.PageResponseDTO;
import edu.scnu.campuswall.api.dto.PostDTO.PostReactionResponseDTO;
import edu.scnu.campuswall.api.dto.PostDTO.PostResponseDTO;
import edu.scnu.campuswall.api.dto.ReportDTO.ReportRequestDTO;
import edu.scnu.campuswall.api.dto.ReportDTO.ReportResponseDTO;
import edu.scnu.campuswall.api.dto.SetReactionStateRequestDTO;
import edu.scnu.campuswall.trigger.http.mapper.PageCursorHttpMapper;
import edu.scnu.campuswall.cases.community.IPostViewCase;
import edu.scnu.campuswall.cases.community.IInteractionCase;
import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.domain.notification.service.INotificationService;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.domain.post.service.IInteractionService;
import edu.scnu.campuswall.domain.post.service.IReportService;
import edu.scnu.campuswall.domain.post.service.IFeedbackService;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.domain.profile.service.IProfileService;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.CommentThreadVO;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1")
public class InteractionController {
    private final IReportService reports;
    private final IFeedbackService feedback;
    private final IPostService posts;
    private final IInteractionService interactions;
    private final INotificationService notifications;
    private final IProfileService profiles;
    private final IInteractionCase interactionCase;
    private final PostResponseMapper mapper;

    private final HttpSession session;

    private final IPostViewCase views;

    public InteractionController(IPostService posts, IInteractionService interactions, INotificationService notifications,
                                 IProfileService profiles, IInteractionCase interactionCase, PostResponseMapper mapper, HttpSession session, IPostViewCase views, IReportService reports, IFeedbackService feedback) {
        this.views = views;
        this.reports = reports;
        this.feedback = feedback;
        this.session = session;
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
        String viewer = authorization == null ? null : session.requireUser(authorization);
        PageVO<CommentThreadVO> threads = interactions.list(postId, sort, page, size, PageCursorHttpMapper.parse(cursor));
        List<CommentResponseDTO> items =
                threads.items().stream().map((CommentThreadVO thread) -> commentDTO(thread.root(), viewer, postAuthor, thread.replies().stream()
                .map((CommentEntity reply) -> commentDTO(reply, viewer, postAuthor, List.of())).toList())).toList();
        return new PageResponseDTO<>(items, threads.hasMore(), PageCursorHttpMapper.encode(threads.nextCursor()));
    }

    @PostMapping("/posts/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponseDTO comment(@PathVariable String id,
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestBody CommentRequestDTO request) {
        String user = session.requireUser(authorization);
        return commentDTO(interactionCase.comment(id, user, request.replyToCommentId(),
                request.content(), MediaHttpMapper.ids(request.images())), user, posts.get(id).authorId(), List.of());
    }

    @PutMapping("/posts/{id}/comments/{commentId}/like")
    public CommentReactionResponseDTO likeComment(@PathVariable String id, @PathVariable String commentId,
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestBody SetReactionStateRequestDTO request) {
        CommentReactionVO reaction =
                interactionCase.likeComment(id, commentId, session.requireUser(authorization), active(request));
        return new CommentReactionResponseDTO(reaction.likes(), reaction.liked());
    }

    @DeleteMapping("/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removePost(@PathVariable String id,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        interactionCase.removePost(id, session.requireUser(authorization));
    }

    @PutMapping("/posts/{id}/like")
    public PostReactionResponseDTO like(@PathVariable String id,
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestBody SetReactionStateRequestDTO request) {
        return reaction(interactionCase.like(id, session.requireUser(authorization), active(request)));
    }

    @PutMapping("/posts/{id}/favorite")
    public PostReactionResponseDTO favorite(@PathVariable String id,
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestBody SetReactionStateRequestDTO request) {
        return reaction(interactionCase.favorite(id, session.requireUser(authorization), active(request)));
    }

    @GetMapping("/me/favorites")
    public PageResponseDTO<PostResponseDTO> favorites(
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        String user = session.requireUser(authorization);
        return mapper.page(views.page(posts.favorites(user, page, size, PageCursorHttpMapper.parse(cursor)), user), user);
    }

    @GetMapping("/me/notifications")
    public PageResponseDTO<NotificationResponseDTO> notifications(
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "comment") String type, @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "20") int size) {
        PageVO<NotificationEntity> inbox =
                notifications.list(session.requireUser(authorization), type, unreadOnly, page, size, PageCursorHttpMapper.parse(cursor));
        List<NotificationResponseDTO> items = inbox.items().stream().map((NotificationEntity event) -> {
            ProfileEntity actor = profiles.get(event.actor());
            Optional<PostAggregate> post = posts.find(event.postId());
            String content = post.map((PostAggregate item) -> item.content()).orElse("帖子已删除");
            String preview = content.substring(0, Math.min(60, content.length()));
            return new NotificationResponseDTO(event.id(), event.type(), actor.nickname(), MediaHttpMapper.url(actor.avatar()), event.postId(),
                    event.commentId(), preview, post.isPresent(), event.content(), event.createdAt(),
                    "verified".equals(actor.verification()));
        }).toList();
        return new PageResponseDTO<>(items, inbox.hasMore(), PageCursorHttpMapper.encode(inbox.nextCursor()));
    }

    @PutMapping("/me/notifications/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markNoticesRead(@RequestHeader(name = "Authorization", required = false) String authorization,
                                @RequestBody MarkNoticesReadRequestDTO request) {
        notifications.markRead(session.requireUser(authorization), request.type(), request.throughNotificationId());
    }

    @PostMapping("/reports")
    public ReportResponseDTO report(@RequestHeader(name = "Authorization", required = false) String authorization,
                                    @RequestBody ReportRequestDTO request) {
        String user = session.requireUser(authorization);
        String postId = request.postId();
        posts.get(postId);
        return new ReportResponseDTO(reports.report(postId, user, request.type(), request.reason(), MediaHttpMapper.ids(request.images())));
    }

    @PostMapping("/feedback")
    public void feedback(@RequestHeader(name = "Authorization", required = false) String authorization,
                         @RequestBody FeedbackRequestDTO request) {
        feedback.feedback(session.requireUser(authorization), request.content());
    }

    private CommentResponseDTO commentDTO(CommentEntity comment, String viewer, String postAuthor, List<CommentResponseDTO> replies) {
        ProfileEntity profile = profiles.get(comment.authorId());
        CommentReactionVO reaction = interactions.commentReaction(comment.id(), viewer);
        String replyAuthorId = comment.replyToId() != null && !comment.replyToId().equals(comment.parentId())
                ? interactions.requireComment(comment.postId(), comment.replyToId()).authorId() : null;
        ProfileEntity replyProfile = replyAuthorId == null ? null : profiles.get(replyAuthorId);
        String replyToAuthor = replyProfile == null ? null : replyProfile.nickname();
        return new CommentResponseDTO(comment.id(), comment.parentId(), profile.nickname(), MediaHttpMapper.url(profile.avatar()),
                comment.content(), MediaHttpMapper.urls(comment.images()), comment.createdAt(), reaction.likes(), reaction.liked(), replies,
                postAuthor.equals(comment.authorId()), replyToAuthor, postAuthor.equals(replyAuthorId),
                "verified".equals(profile.verification()), replyProfile != null && "verified".equals(replyProfile.verification()));
    }

    private static boolean active(SetReactionStateRequestDTO request) {
        if (request.active() == null) throw BusinessException.invalid("请选择目标互动状态");
        return request.active();
    }

    private static PostReactionResponseDTO reaction(InteractionVO value) {
        return new PostReactionResponseDTO(value.likes(), value.comments(), value.liked(), value.favorited());
    }
}
