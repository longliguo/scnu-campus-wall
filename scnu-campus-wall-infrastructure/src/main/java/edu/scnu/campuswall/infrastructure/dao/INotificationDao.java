package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.domain.community.model.PageCursor;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;
import java.util.Map;

@Mapper
public interface INotificationDao {
    int insert(@Param("id") String id, @Param("recipient") String recipient, @Param("actor") String actor,
               @Param("type") String type, @Param("postId") String postId, @Param("commentId") String commentId,
               @Param("content") String content);
    int removeLike(@Param("recipient") String recipient, @Param("actor") String actor,
                   @Param("postId") String postId, @Param("commentId") String commentId);
    List<Map<String, Object>> find(@Param("recipient") String recipient, @Param("type") String type,
                                   @Param("unreadOnly") boolean unreadOnly, @Param("limit") int limit,
                                   @Param("offset") long offset, @Param("cursor") PageCursor cursor);
    int markAllRead(@Param("recipient") String recipient);
    int markThrough(@Param("recipient") String recipient, @Param("type") String type, @Param("throughId") String throughId);
}
