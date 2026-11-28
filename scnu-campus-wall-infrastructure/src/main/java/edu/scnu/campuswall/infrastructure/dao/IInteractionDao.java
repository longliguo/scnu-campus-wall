package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.infrastructure.dao.po.CommentPO;
import edu.scnu.campuswall.infrastructure.dao.po.CommentReactionPO;
import edu.scnu.campuswall.infrastructure.dao.po.PostInteractionPO;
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

    List<PostInteractionPO> listPostInteractionsByPostIds(@Param("postIds") List<String> postIds, @Param("userId") String userId);

    PostInteractionPO getPostInteractionByPostId(@Param("postId") String postId, @Param("userId") String userId);

    CommentPO getCommentById(@Param("id") String id);

    List<CommentPO> listRootCommentsByPostId(@Param("postId") String postId, @Param("byHeat") boolean byHeat,
                                           @Param("limit") int limit, @Param("offset") long offset, @Param("cursor") PagePositionVO cursor);

    List<CommentPO> listRepliesByRootIds(@Param("postId") String postId, @Param("rootIds") List<String> rootIds);

    CommentReactionPO getCommentReactionByCommentId(@Param("id") String id, @Param("userId") String userId);

    int insertComment(@Param("id") String id, @Param("postId") String postId, @Param("userId") String userId,
                   @Param("parentId") String parentId, @Param("replyToId") String replyToId,
                   @Param("content") String content, @Param("mediaId") String mediaId);



}
