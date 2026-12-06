package edu.scnu.campuswall.domain.post.adapter.repository;

import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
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
    PageVO<CommentThreadVO> commentThreads(String postId, boolean byHeat, int page, int size, PagePositionVO cursor);
    Optional<CommentEntity> findComment(String id);
    /** 持有所属帖子锁后读取并锁定最新评论，避免复用删除前的快照。 */
    Optional<CommentEntity> lockComment(String id);
    boolean setCommentLike(String commentId, String user, boolean active);
    java.util.Map<String, CommentReactionVO> commentReactions(List<String> ids, String user);
    List<CommentEntity> findComments(List<String> ids);
    CommentReactionVO commentReaction(String commentId, String user);
    CommentEntity insertComment(CommentEntity comment);
    PageVO<CommentEntity> replies(String postId, String rootId, int size, PagePositionVO cursor);
}
