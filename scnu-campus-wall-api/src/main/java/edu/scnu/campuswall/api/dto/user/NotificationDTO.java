package edu.scnu.campuswall.api.dto.user;

import java.time.Instant;

/**
 * 通知展示和标记已读的契约分组，二者共同维护收件箱中的通知与阅读状态。
 * 本类仅组织相关 DTO 类型，不作为请求或响应实例，也不代表领域聚合。
 */
public final class NotificationDTO {
    private NotificationDTO() {
    }

    /**
     * 通知列表展示数据。
     */
    public record NotificationResponseDTO(String id, String type, String actor, String avatar, String postId,
                                          String commentId, String postPreview, Boolean postAvailable, String content,
                                          Instant createdAt, Boolean actorVerified) {
    }

    /** 当前用户指定类别的未读总数，不受列表分页影响。 */
    public record UnreadCountResponseDTO(Long count) {
    }

    /**
     * 标记通知已读；throughNotificationId 为指定类别的已读截止位置。
     */
    public record MarkNoticesReadRequestDTO(String type, String throughNotificationId) {
    }
}
