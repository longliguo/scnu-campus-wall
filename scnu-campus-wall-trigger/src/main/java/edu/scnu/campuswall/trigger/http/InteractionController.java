package edu.scnu.campuswall.trigger.http;

import edu.scnu.campuswall.trigger.http.mapper.MediaHttpMapper;

import edu.scnu.campuswall.trigger.http.mapper.CommunityResponseMapper;

import edu.scnu.campuswall.trigger.http.mapper.PostResponseMapper;

import edu.scnu.campuswall.cases.community.model.NotificationView;

import edu.scnu.campuswall.cases.community.model.CommentView;

import edu.scnu.campuswall.cases.community.ICommunityViewCase;

import edu.scnu.campuswall.api.dto.CommentDTO.CommentReactionResponseDTO;
import edu.scnu.campuswall.api.dto.CommentDTO.CommentRequestDTO;
import edu.scnu.campuswall.api.dto.CommentDTO.CommentResponseDTO;
import edu.scnu.campuswall.api.dto.FeedbackRequestDTO;
import edu.scnu.campuswall.api.dto.NotificationDTO.MarkNoticesReadRequestDTO;
import edu.scnu.campuswall.api.dto.NotificationDTO.NotificationResponseDTO;
import edu.scnu.campuswall.api.dto.NotificationDTO.UnreadCountResponseDTO;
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
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.domain.post.service.IReportService;
import edu.scnu.campuswall.domain.post.service.IFeedbackService;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/api/v1")
public class InteractionController {
    private final IReportService reports;
    private final IFeedbackService feedback;
    private final IPostService posts;
    private final INotificationService notifications;
    private final ICommunityViewCase communityViews;
    private final IInteractionCase interactionCase;
    private final PostResponseMapper mapper;

    private final BearerTokenHttpResolver session;

    private final IPostViewCase views;

    public InteractionController(IPostService posts, INotificationService notifications,
                                 ICommunityViewCase communityViews, IInteractionCase interactionCase, PostResponseMapper mapper, BearerTokenHttpResolver session, IPostViewCase views, IReportService reports, IFeedbackService feedback) {
        this.views = views;
        this.reports = reports;
        this.feedback = feedback;
        this.session = session;
        this.posts = posts;
        this.notifications = notifications;
        this.communityViews = communityViews;
        this.interactionCase = interactionCase;
        this.mapper = mapper;
    }

    @GetMapping("/posts/{id}/comments")
    public PageResponseDTO<CommentResponseDTO> comments(@PathVariable String id,
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "heat") String sort, @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        String viewer = authorization == null ? null : session.requireUser(authorization);
        PageVO<CommentView> result = communityViews.comments(id, viewer, sort, page, size, PageCursorHttpMapper.parse(cursor));
        return new PageResponseDTO<>(result.items().stream().map(CommunityResponseMapper::comment).toList(), result.hasMore(), PageCursorHttpMapper.encode(result.nextCursor()));
    }

    @GetMapping("/posts/{id}/comments/{commentId}/thread")
    public CommentResponseDTO commentThread(@PathVariable String id, @PathVariable String commentId,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        String viewer = authorization == null ? null : session.requireUser(authorization);
        return CommunityResponseMapper.comment(communityViews.thread(id, commentId, viewer));
    }

    @GetMapping("/posts/{id}/comments/{rootCommentId}/replies")
    public PageResponseDTO<CommentResponseDTO> replies(@PathVariable String id, @PathVariable String rootCommentId,
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "20") int size) {
        String viewer = authorization == null ? null : session.requireUser(authorization);
        PageVO<CommentView> result = communityViews.replies(id, rootCommentId, viewer, size, PageCursorHttpMapper.parse(cursor));
        return new PageResponseDTO<>(result.items().stream().map(CommunityResponseMapper::comment).toList(), result.hasMore(), PageCursorHttpMapper.encode(result.nextCursor()));
    }

    @PostMapping("/posts/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponseDTO comment(@PathVariable String id,
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestBody CommentRequestDTO request) {
        String user = session.requireUser(authorization);
        return CommunityResponseMapper.comment(communityViews.comment(interactionCase.comment(id, user, request.replyToCommentId(),
                request.content(), MediaHttpMapper.ids(request.images())), user));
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
        return mapper.page(views.page(posts.favorites(user, page, size, PageCursorHttpMapper.parse(cursor)), user));
    }

    @GetMapping("/me/notifications")
    public PageResponseDTO<NotificationResponseDTO> notifications(
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "comment") String type, @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "20") int size) {
        PageVO<NotificationView> result = communityViews.notifications(session.requireUser(authorization), type, unreadOnly, page, size, PageCursorHttpMapper.parse(cursor));
        return new PageResponseDTO<>(result.items().stream().map(CommunityResponseMapper::notification).toList(), result.hasMore(), PageCursorHttpMapper.encode(result.nextCursor()));
    }

    @GetMapping("/me/notifications/unread-count")
    public UnreadCountResponseDTO unreadCount(
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestParam String type) {
        return new UnreadCountResponseDTO(
                notifications.unreadCount(session.requireUser(authorization), type));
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

    private static boolean active(SetReactionStateRequestDTO request) {
        if (request.active() == null) throw BusinessException.invalid("请选择目标互动状态");
        return request.active();
    }

    private static PostReactionResponseDTO reaction(InteractionVO value) {
        return new PostReactionResponseDTO(value.likes(), value.comments(), value.liked(), value.favorited());
    }
}
