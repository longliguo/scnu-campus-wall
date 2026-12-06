package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.infrastructure.dao.po.CommentPO;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 帖子、评论的点赞收藏及评论数据访问；举报和反馈由独立 DAO 负责。 */
@Mapper
public interface IInteractionDao {
    int insertPostLike(@Param("postId") String postId, @Param("userId") String userId);

    int deletePostLike(@Param("postId") String postId, @Param("userId") String userId);

    int insertPostFavorite(@Param("postId") String postId, @Param("userId") String userId);

    int deletePostFavorite(@Param("postId") String postId, @Param("userId") String userId);

    int insertCommentLike(@Param("commentId") String commentId, @Param("userId") String userId);

    int deleteCommentLike(@Param("commentId") String commentId, @Param("userId") String userId);



    List<CommentPO> listCommentsByIds(@Param("ids") List<String> ids);
    /** 计数与输入 ID 顺序一致，缺失点赞返回零。 */
    List<Long> countCommentLikesByIds(@Param("ids") List<String> ids);
    List<String> listLikedCommentIdsByUserId(@Param("ids") List<String> ids, @Param("userId") String userId);
    CommentPO getCommentById(@Param("id") String id);
    CommentPO getCommentByIdForUpdate(@Param("id") String id);

    List<CommentPO> listRootCommentsByPostId(@Param("postId") String postId, @Param("byHeat") boolean byHeat,
                                           @Param("limit") int limit, @Param("offset") long offset, @Param("cursor") PagePositionVO cursor);

    List<CommentPO> listReplyPreviewsByRootIds(@Param("postId") String postId, @Param("rootIds") List<String> rootIds, @Param("limit") int limit);


    int insertComment(@Param("row") CommentPO row);



    List<CommentPO> listRepliesByRootId(@Param("postId") String postId, @Param("rootId") String rootId,
            @Param("limit") int limit, @Param("cursor") PagePositionVO cursor);

    /** 计数按输入 postIds 的顺序返回，重复 ID 保留对应计数，缺失记录返回 0。 */
    List<Long> countPostLikesByPostIds(@Param("postIds") List<String> postIds);
    /** 计数按输入 postIds 的顺序返回，重复 ID 保留对应计数，缺失记录返回 0。 */
    List<Long> countCommentsByPostIds(@Param("postIds") List<String> postIds);
    List<String> listLikedPostIdsByUserId(@Param("postIds") List<String> postIds, @Param("userId") String userId);
    List<String> listFavoritePostIdsByUserId(@Param("postIds") List<String> postIds, @Param("userId") String userId);
    Long countCommentLikesById(@Param("id") String id);
    Boolean getCommentLikedByUserId(@Param("id") String id, @Param("userId") String userId);
    Long countCommentHeatById(@Param("id") String id);
    List<CommentPO> listCommentsForModeration(@Param("keyword") String keyword, @Param("postId") String postId,
            @Param("limit") int limit, @Param("cursor") PagePositionVO cursor);
    List<CommentPO> listCommentsForModerationPage(@Param("keyword") String keyword, @Param("postId") String postId,
            @Param("limit") int limit, @Param("offset") long offset);
    long countCommentsForModeration(@Param("keyword") String keyword, @Param("postId") String postId);
}
