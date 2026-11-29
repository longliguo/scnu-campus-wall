package edu.scnu.campuswall.cases.community.model;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
/** 通知及当前页关联数据；帖子删除时 post 为空。 */
public record NotificationView(NotificationEntity event, ProfileEntity actor, PostAggregate post) {}
