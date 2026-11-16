package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.domain.community.model.PageCursor;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;
import java.util.Map;

@Mapper
public interface IInteractionDao {
    int addRelation(@Param("kind") String kind, @Param("id") String id, @Param("userId") String userId);
    int removeRelation(@Param("kind") String kind, @Param("id") String id, @Param("userId") String userId);
    List<Map<String, Object>> statuses(@Param("postIds") List<String> postIds, @Param("userId") String userId);
    Map<String, Object> status(@Param("postId") String postId, @Param("userId") String userId);
    Map<String, Object> findComment(@Param("id") String id);
    List<Map<String, Object>> commentRoots(@Param("postId") String postId, @Param("byHeat") boolean byHeat,
                                          @Param("limit") int limit, @Param("offset") long offset, @Param("cursor") PageCursor cursor);
    List<Map<String, Object>> commentReplies(@Param("postId") String postId, @Param("rootIds") List<String> rootIds);
    Map<String, Object> commentReaction(@Param("id") String id, @Param("userId") String userId);
    int addComment(@Param("id") String id, @Param("postId") String postId, @Param("userId") String userId,
                   @Param("parentId") String parentId, @Param("replyToId") String replyToId,
                   @Param("content") String content, @Param("mediaId") String mediaId);
    int report(@Param("id") String id, @Param("postId") String postId, @Param("userId") String userId,
               @Param("type") String type, @Param("reason") String reason);
    int reportMedia(@Param("reportId") String reportId, @Param("position") int position, @Param("mediaId") String mediaId);
    int feedback(@Param("userId") String userId, @Param("content") String content);
}
