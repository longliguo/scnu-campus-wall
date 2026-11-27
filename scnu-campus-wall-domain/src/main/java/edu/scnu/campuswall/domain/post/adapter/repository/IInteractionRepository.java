package edu.scnu.campuswall.domain.post.adapter.repository;

import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.domain.community.model.PageVO;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.CommentThreadVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;

import java.util.List;
import java.util.Optional;
import java.util.HashMap;

public interface IInteractionRepository {
    boolean setLike(String postId, String user, boolean active);
    boolean setFavorite(String postId, String user, boolean active);
    default java.util.Map<String, InteractionVO> statuses(List<String> postIds, String user) {
        HashMap<String, InteractionVO> result = new java.util.HashMap<String, InteractionVO>();
        for (String postId : postIds) {
            result.put(postId, status(postId, user));
        }
        return result;
    }
    InteractionVO status(String postId, String user);
    PageVO<CommentThreadVO> commentThreads(String postId, boolean byHeat, int page, int size, PageCursor cursor);
    Optional<CommentEntity> findComment(String id);
    boolean setCommentLike(String commentId, String user, boolean active);
    CommentReactionVO commentReaction(String commentId, String user);
    CommentEntity addComment(String postId, String user, String parentId, String replyToId, String content, List<String> images);
    boolean report(String postId, String user, String type, String reason, List<String> images);
    void feedback(String user, String content);
}
