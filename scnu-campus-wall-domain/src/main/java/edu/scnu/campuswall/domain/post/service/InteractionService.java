package edu.scnu.campuswall.domain.post.service;

import edu.scnu.campuswall.domain.community.model.CommunityException;
import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.domain.community.model.PageVO;
import edu.scnu.campuswall.domain.post.adapter.repository.IInteractionRepository;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.CommentThreadVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Profile({"local", "test-memory"})
public class InteractionService {
    private final IInteractionRepository interactions;
    private final MediaService media;

    public InteractionService(IInteractionRepository interactions, MediaService media) {
        this.interactions = interactions;
        this.media = media;
    }

    public record AddedComment(CommentEntity comment, String replyTo) {}

    public AddedComment comment(String postId, String user, String parentId, String content, List<String> images) {
        List<String> attachments = images == null ? List.of() : images;
        if (attachments.size() > 1) throw CommunityException.invalid("每条评论最多添加一张图片");
        String body = content == null ? "" : content.strip();
        if (body.length() > 500 || (body.isEmpty() && attachments.isEmpty())) {
            throw CommunityException.invalid("请填写 500 字以内的评论或添加图片");
        }
        attachments.forEach(url -> media.requireOwner(url, user));
        CommentEntity parent = parentId == null ? null : interactions.findComment(parentId)
                .filter(item -> postId.equals(item.postId()))
                .orElseThrow(() -> CommunityException.invalid("回复目标不属于当前帖子"));
        String threadId = parent == null ? null : (parent.parentId() == null ? parentId : parent.parentId());
        return new AddedComment(interactions.addComment(postId, user, threadId, parentId, body, attachments),
                parent == null ? null : parent.authorId());
    }

    public PageVO<CommentThreadVO> list(String postId, String sort, int page, int size, PageCursor cursor) {
        if (!"time".equals(sort) && !"heat".equals(sort)) {
            throw CommunityException.invalid("请选择有效的评论排序");
        }
        return interactions.commentThreads(postId, "heat".equals(sort), page, size, cursor);
    }

    public boolean like(String postId, String user, boolean active) {
        return interactions.setLike(postId, user, active);
    }

    public CommentEntity requireComment(String postId, String commentId) {
        return interactions.findComment(commentId).filter(comment -> postId.equals(comment.postId()))
                .orElseThrow(() -> CommunityException.missing("评论不存在"));
    }

    public boolean likeComment(String commentId, String user, boolean active) {
        return interactions.setCommentLike(commentId, user, active);
    }

    public CommentReactionVO commentReaction(String commentId, String user) {
        return interactions.commentReaction(commentId, user);
    }

    public void favorite(String postId, String user, boolean active) {
        interactions.setFavorite(postId, user, active);
    }

    public java.util.Map<String, InteractionVO> statuses(List<String> postIds, String user) {
        return interactions.statuses(postIds, user);
    }

    public InteractionVO status(String postId, String user) {
        return interactions.status(postId, user);
    }

    public boolean report(String postId, String user, String type, String reason, List<String> images) {
        String category = type == null ? "其他原因" : requireText(type, 30, "举报类型");
        String description = requireText(reason, 200, "举报描述");
        List<String> evidence = images == null ? List.of() : images;
        if (evidence.size() > 3) throw CommunityException.invalid("举报最多添加三张图片");
        evidence.forEach(url -> media.requireOwner(url, user));
        return interactions.report(postId, user, category, description, evidence);
    }

    public void feedback(String user, String content) {
        interactions.feedback(user, requireText(content, 1000, "反馈内容"));
    }

    private static String requireText(String value, int limit, String label) {
        String text = value == null ? "" : value.strip();
        if (text.isEmpty() || text.length() > limit) {
            throw CommunityException.invalid(label + "应为 1 至 " + limit + " 个字符");
        }
        return text;
    }
}
