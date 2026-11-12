package edu.scnu.campuswall.domain.post.adapter.repository;

import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;

import java.util.List;
import java.util.Optional;

public interface IInteractionRepository {
    boolean setLike(String postId, String user, boolean active);
    boolean setFavorite(String postId, String user, boolean active);
    InteractionVO status(String postId, String user);
    List<String> favoritePosts(String user);
    List<CommentEntity> comments(String postId);
    Optional<CommentEntity> findComment(String id);
    boolean setCommentLike(String commentId, String user, boolean active);
    CommentReactionVO commentReaction(String commentId, String user);
    CommentEntity addComment(String postId, String user, String parentId, String replyToId, String content, List<String> images);
    boolean report(String postId, String user, String type, String reason, List<String> images);
    void feedback(String user, String content);
}
