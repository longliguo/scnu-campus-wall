package edu.scnu.campuswall.domain.post.service.impl;

import edu.scnu.campuswall.domain.post.service.IInteractionService;
import edu.scnu.campuswall.domain.post.service.IMediaService;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.adapter.repository.IInteractionRepository;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.CommentThreadVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class InteractionServiceImpl implements IInteractionService {
    private final IInteractionRepository interactions;
    private final IMediaService media;

    public InteractionServiceImpl(IInteractionRepository interactions, IMediaService media) {
        this.interactions = interactions;
        this.media = media;
    }


    @Override
    public AddedComment comment(String postId, String user, String parentId, String content, List<String> images) {
        CommentEntity parent = parentId == null ? null : interactions.lockComment(parentId)
                .filter((CommentEntity item) -> postId.equals(item.postId()))
                .orElseThrow(() -> BusinessException.invalid("回复目标不属于当前帖子"));
        String threadId = parent == null ? null : (parent.parentId() == null ? parentId : parent.parentId());
        CommentEntity comment = CommentEntity.create(postId, user, threadId, parentId, content, images);
        comment.images().forEach((String mediaId) -> media.requireOwner(mediaId, user));
        return new AddedComment(interactions.insertComment(comment), parent == null ? null : parent.authorId());
    }

    @Override
    public PageVO<CommentThreadVO> list(String postId, String sort, int page, int size, PagePositionVO cursor) {
        if (!"time".equals(sort) && !"heat".equals(sort)) {
            throw BusinessException.invalid("请选择有效的评论排序");
        }
        return interactions.commentThreads(postId, "heat".equals(sort), page, size, cursor);
    }

    @Override
    public boolean like(String postId, String user, boolean active) {
        return interactions.setLike(postId, user, active);
    }

    @Override
    public CommentEntity requireReplyTarget(String postId, String commentId) {
        return interactions.findComment(commentId).filter((CommentEntity item) -> postId.equals(item.postId()))
                .orElseThrow(() -> BusinessException.invalid("回复目标不属于当前帖子"));
    }

    @Override
    public CommentEntity requireComment(String postId, String commentId) {
        return interactions.findComment(commentId).filter((CommentEntity comment) -> postId.equals(comment.postId()))
                .orElseThrow(() -> BusinessException.missing("评论不存在"));
    }

    @Override
    public CommentEntity lockComment(String postId, String commentId) {
        return interactions.lockComment(commentId).filter((CommentEntity comment) -> postId.equals(comment.postId()))
                .orElseThrow(() -> BusinessException.missing("评论不存在"));
    }

    @Override
    public boolean likeComment(String commentId, String user, boolean active) {
        return interactions.setCommentLike(commentId, user, active);
    }

    @Override
    public java.util.Map<String, CommentReactionVO> commentReactions(List<String> ids, String user) {
        return ids.isEmpty() ? java.util.Map.of() : interactions.commentReactions(ids, user);
    }

    @Override
    public List<CommentEntity> findComments(List<String> ids) {
        return ids.isEmpty() ? List.of() : interactions.findComments(ids);
    }

    @Override
    public CommentReactionVO commentReaction(String commentId, String user) {
        return interactions.commentReaction(commentId, user);
    }

    @Override
    public void favorite(String postId, String user, boolean active) {
        interactions.setFavorite(postId, user, active);
    }

    @Override
    public java.util.Map<String, InteractionVO> statuses(List<String> postIds, String user) {
        return interactions.statuses(postIds, user);
    }

    @Override
    public InteractionVO status(String postId, String user) {
        return interactions.status(postId, user);
    }

    @Override
    public PageVO<CommentEntity> replies(String postId, String rootId, int size, PagePositionVO cursor) {
        edu.scnu.campuswall.types.paging.Pagination.offset(1, size);
        CommentEntity root = requireComment(postId, rootId);
        if (root.parentId() != null) {
            throw BusinessException.invalid("请选择根评论加载回复");
        }
        return interactions.replies(postId, rootId, size, cursor);
    }

}
