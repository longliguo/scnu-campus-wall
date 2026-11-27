package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.domain.community.model.PageCursor;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface IPostDao {
    String categoryId(@Param("code") String code);
    int insert(@Param("id") String id, @Param("authorId") String authorId, @Param("categoryId") String categoryId,
               @Param("content") String content, @Param("contactType") String contactType,
               @Param("contactAccount") String contactAccount, @Param("pinned") boolean pinned,
               @Param("pinOrder") long pinOrder);
    int insertMedia(@Param("postId") String postId, @Param("position") int position, @Param("mediaId") String mediaId);
    List<Map<String, Object>> page(@Param("category") String category,
                                   @Param("author") String author,
                                   @Param("hot") boolean hot,
                                   @Param("limit") int limit, @Param("offset") long offset, @Param("cursor") PageCursor cursor);
    List<Map<String, Object>> findVisibleByIds(@Param("postIds") List<String> postIds,
                                               @Param("category") String category, @Param("author") String author);
    List<Map<String, Object>> favorites(@Param("userId") String userId, @Param("limit") int limit,
                                        @Param("offset") long offset, @Param("cursor") PageCursor cursor);
    Map<String, Object> find(@Param("id") String id, @Param("lock") boolean lock);
    List<Map<String, Object>> media(@Param("postIds") List<String> postIds);
    int updateViews(@Param("id") String id, @Param("views") long views);
    int remove(@Param("id") String id);
}
