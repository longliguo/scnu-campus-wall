package edu.scnu.campuswall.domain.post.service;

import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.CommentThreadVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import java.util.List;

/** Interaction 领域能力契约。 */
public interface IInteractionService {
    record AddedComment(CommentEntity comment, String replyTo) {}
    AddedComment comment(String postId, String user, String parentId, String content, List<String> images);
    PageVO<CommentThreadVO> list(String postId, String sort, int page, int size, PagePositionVO cursor);
    boolean like(String postId, String user, boolean active);
    CommentEntity requireReplyTarget(String postId, String commentId);
    CommentEntity requireComment(String postId, String commentId);
    CommentEntity lockComment(String postId, String commentId);
    boolean likeComment(String commentId, String user, boolean active);
    java.util.Map<String, CommentReactionVO> commentReactions(List<String> ids, String user);
    List<CommentEntity> findComments(List<String> ids);
    CommentReactionVO commentReaction(String commentId, String user);
    void favorite(String postId, String user, boolean active);
    java.util.Map<String, InteractionVO> statuses(List<String> postIds, String user);
    InteractionVO status(String postId, String user);
    PageVO<CommentEntity> replies(String postId, String rootId, int size, PagePositionVO cursor);
}
