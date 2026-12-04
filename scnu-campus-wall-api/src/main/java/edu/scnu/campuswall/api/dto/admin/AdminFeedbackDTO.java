package edu.scnu.campuswall.api.dto.admin;

import java.time.Instant;

/** 仅组织管理端反馈查询与处理契约。 */
public final class AdminFeedbackDTO {
    private AdminFeedbackDTO() {}
    public record ProcessRequestDTO(String remark) {}
    public record FeedbackResponseDTO(String id, String userId, String content, String status,
            String processedBy, Instant updatedAt, String processingRemark, Instant createdAt) {}
}
