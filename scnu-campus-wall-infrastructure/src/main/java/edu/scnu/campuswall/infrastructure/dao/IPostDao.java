package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.infrastructure.dao.po.PostMediaPO;
import edu.scnu.campuswall.infrastructure.dao.po.PostPO;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import edu.scnu.campuswall.infrastructure.dao.po.PostCategoryPO;
import edu.scnu.campuswall.infrastructure.dao.po.PostFavoritePO;

/** 帖子及其媒体关系读写；关联查询返回帖子列表所需数据。 */
@Mapper
public interface IPostDao {
    List<PostCategoryPO> listCategoriesByCodes(@Param("codes") List<String> codes);
    String getCategoryIdByCode(@Param("code") String code);
    int insertPost(@Param("row") PostPO row);
    int insertPostMedia(@Param("row") PostMediaPO row);
    List<PostPO> listPosts(@Param("category") String category,
                                   @Param("author") String author,
                                   @Param("hot") boolean hot,
                                   @Param("limit") int limit, @Param("offset") long offset, @Param("cursor") PagePositionVO cursor);
    List<PostPO> listVisiblePostsByIds(@Param("postIds") List<String> postIds,
                                               @Param("category") String category, @Param("author") String author);
    List<PostFavoritePO> listFavoritePostsByUserId(@Param("userId") String userId, @Param("limit") int limit,
                                        @Param("offset") long offset, @Param("cursor") PagePositionVO cursor);
    PostPO getPostById(@Param("id") String id, @Param("lock") boolean lock);
    List<PostMediaPO> listPostMediaByPostIds(@Param("postIds") List<String> postIds);
    int updatePostViewCount(@Param("id") String id, @Param("views") long views);
    int updatePostDeleted(@Param("id") String id);
    List<PostCategoryPO> listCategoriesByIds(@Param("ids") List<String> ids);
    List<PostPO> listPostsForModeration(@Param("keyword") String keyword, @Param("limit") int limit,
            @Param("cursor") PagePositionVO cursor);
    List<PostPO> listPostsForModerationPage(@Param("keyword") String keyword, @Param("limit") int limit,
            @Param("offset") long offset);
    long countPostsForModeration(@Param("keyword") String keyword);
}
