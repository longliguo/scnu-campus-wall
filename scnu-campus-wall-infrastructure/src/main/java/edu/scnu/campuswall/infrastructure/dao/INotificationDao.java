package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.infrastructure.dao.po.NotificationPO;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/** 通知记录读写及已读时间更新，不编排通知触发流程。 */
@Mapper
public interface INotificationDao {
    int insertNotification(@Param("row") NotificationPO row);
    int deleteLikeNotification(@Param("recipient") String recipient, @Param("actor") String actor,
                   @Param("postId") String postId, @Param("commentId") String commentId);
    List<NotificationPO> listNotifications(@Param("recipient") String recipient, @Param("type") String type,
                                   @Param("unreadOnly") boolean unreadOnly, @Param("limit") int limit,
                                   @Param("offset") long offset, @Param("cursor") PagePositionVO cursor);
    long countUnreadNotifications(@Param("recipient") String recipient, @Param("type") String type);
    int updateReadTimeByRecipient(@Param("recipient") String recipient);
    int updateReadTimeThroughNotification(@Param("recipient") String recipient, @Param("type") String type, @Param("throughId") String throughId);
    int deleteNotificationsByUser(@Param("userId") String userId);
    int deleteNotificationsByDeletedContent(@Param("postId") String postId);
}
