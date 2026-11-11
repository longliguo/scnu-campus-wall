package edu.scnu.campuswall.domain.post.adapter.repository;

import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;

import java.util.List;
import java.util.Optional;

public interface IInteractionRepository {
    boolean setLike(long postId, String user, boolean active);
    boolean setFavorite(long postId, String user, boolean active);
    InteractionVO status(long postId, String user);
    List<Long> favoritePosts(String user);
    List<CommentEntity> comments(long postId);
    Optional<CommentEntity> findComment(long id);
    boolean setCommentLike(long commentId, String user, boolean active);
    CommentReactionVO commentReaction(long commentId, String user);
    CommentEntity addComment(long postId, String user, Long parentId, String content, List<String> images);
    boolean report(long postId, String user, String type, String reason, List<String> images);
    void feedback(String user, String content);
}
