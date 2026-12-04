package edu.scnu.campuswall.trigger.http.user.mapper;
import edu.scnu.campuswall.cases.community.model.CommentView;
import edu.scnu.campuswall.cases.community.model.NotificationView;
import edu.scnu.campuswall.api.dto.user.CommentDTO.CommentResponseDTO;
import edu.scnu.campuswall.api.dto.user.NotificationDTO.NotificationResponseDTO;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import edu.scnu.campuswall.trigger.http.mapper.PageCursorHttpMapper;
import edu.scnu.campuswall.trigger.http.mapper.MediaHttpMapper;
public final class CommunityResponseMapper {
    private static final int NOTIFICATION_PREVIEW_LENGTH = 60;
    private CommunityResponseMapper() {}
    public static CommentResponseDTO comment(CommentView view) {
        CommentEntity c = view.comment(); ProfileEntity author = view.author(); ProfileEntity reply = view.replyAuthor();
        return new CommentResponseDTO(c.id(), c.parentId(), author.nickname(), MediaHttpMapper.url(author.avatar()),
                c.content(), MediaHttpMapper.urls(c.images()), c.createdAt(), view.reaction().likes(), view.reaction().liked(),
                view.replies().stream().map(CommunityResponseMapper::comment).toList(), view.postAuthor(), reply == null ? null : reply.nickname(),
                view.replyToPostAuthor(), author.isVerified(), reply != null && reply.isVerified(),
                view.repliesHasMore(), PageCursorHttpMapper.encode(view.repliesNextCursor()));
    }
    public static NotificationResponseDTO notification(NotificationView view) {
        NotificationEntity e = view.event(); ProfileEntity actor = view.actor();
        String content = view.post() == null ? "帖子已删除" : view.post().content();
        return new NotificationResponseDTO(e.id(), e.type(), actor.nickname(), MediaHttpMapper.url(actor.avatar()), e.postId(),
                e.commentId(), content.substring(0, Math.min(NOTIFICATION_PREVIEW_LENGTH, content.length())), view.post() != null, e.content(), e.createdAt(), actor.isVerified());
    }
}
