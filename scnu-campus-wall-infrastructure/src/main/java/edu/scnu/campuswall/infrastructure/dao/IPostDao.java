package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.infrastructure.dao.po.PostMediaPO;
import edu.scnu.campuswall.infrastructure.dao.po.PostPO;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 帖子及其媒体关系读写；关联查询返回帖子列表所需数据。 */
@Mapper
public interface IPostDao {
    String getCategoryIdByCode(@Param("code") String code);
    int insertPost(@Param("id") String id, @Param("authorId") String authorId, @Param("categoryId") String categoryId,
               @Param("content") String content, @Param("contactType") String contactType,
               @Param("contactAccount") String contactAccount, @Param("pinned") boolean pinned,
               @Param("pinOrder") long pinOrder);
    int insertPostMedia(@Param("postId") String postId, @Param("position") int position, @Param("mediaId") String mediaId);
    List<PostPO> listPosts(@Param("category") String category,
                                   @Param("author") String author,
                                   @Param("hot") boolean hot,
                                   @Param("limit") int limit, @Param("offset") long offset, @Param("cursor") PagePositionVO cursor);
    List<PostPO> listVisiblePostsByIds(@Param("postIds") List<String> postIds,
                                               @Param("category") String category, @Param("author") String author);
    List<PostPO> listFavoritePostsByUserId(@Param("userId") String userId, @Param("limit") int limit,
                                        @Param("offset") long offset, @Param("cursor") PagePositionVO cursor);
    PostPO getPostById(@Param("id") String id, @Param("lock") boolean lock);
    List<PostMediaPO> listPostMediaByPostIds(@Param("postIds") List<String> postIds);
    int updatePostViewCount(@Param("id") String id, @Param("views") long views);
    int updatePostRemoveTime(@Param("id") String id);
}
