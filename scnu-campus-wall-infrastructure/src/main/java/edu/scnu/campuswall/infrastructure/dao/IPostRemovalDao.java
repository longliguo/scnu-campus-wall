package edu.scnu.campuswall.infrastructure.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/** 帖子领域内容生命周期的批量持久化操作。 */
@Mapper
public interface IPostRemovalDao {
    List<String> listAffectedPostIdsByAuthor(@Param("userId") String userId, @Param("cursor") String cursor);
    int updateCommentsDeletedByPost(@Param("postId") String postId);
    int updateCommentsDeletedByAuthor(@Param("postId") String postId, @Param("userId") String userId);
    int updateCommentDeleted(@Param("postId") String postId, @Param("id") String id);
    int updateRepliesDeletedByParent(@Param("postId") String postId);
    int deletePostLikesByPost(@Param("postId") String postId);
    int deletePostFavoritesByPost(@Param("postId") String postId);
    int deleteCommentLikesByDeletedComments(@Param("postId") String postId);
    int deletePostLikesByUser(@Param("userId") String userId);
    int deletePostFavoritesByUser(@Param("userId") String userId);
    int deleteCommentLikesByUser(@Param("userId") String userId);
    int updateReportsDeletedByPost(@Param("postId") String postId);
    int updateReportsDeletedByUser(@Param("userId") String userId);
    int updateFeedbackDeletedByUser(@Param("userId") String userId);
    String getCategoryIdForUpdate(@Param("code") String code);
    long countActivePostsByCategory(@Param("code") String code);
    int updateCategoryDeleted(@Param("code") String code);
    List<String> listActiveCategoryCodes();
}
