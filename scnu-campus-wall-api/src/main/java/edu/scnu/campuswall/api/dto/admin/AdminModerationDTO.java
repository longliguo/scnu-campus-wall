package edu.scnu.campuswall.api.dto.admin;

import java.time.Instant;
import java.util.List;

/** 后台内容、举报和用户处置契约；与校园用户可提交的数据隔离。 */
public final class AdminModerationDTO {
    private AdminModerationDTO() {}
    public record ContentResponseDTO(String id, String postId, String authorId, String content, List<String> images, Instant createdAt) {}
    public record UserResponseDTO(String id, String userCode, String nickname, Boolean banned, Instant createdAt) {}
    public record BanRequestDTO(Boolean banned) {}
    public record ReportRequestDTO(String status, String reason) {}
    public record ReportResponseDTO(String id, String postId, String reporterId, String type, String reason,
            List<String> images, String status, String processedBy, Instant processedAt, String processingReason, Instant createdAt) {}
}
