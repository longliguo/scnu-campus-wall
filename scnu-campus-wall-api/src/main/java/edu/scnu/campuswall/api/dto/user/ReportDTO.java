package edu.scnu.campuswall.api.dto.user;

import java.util.List;

/**
 * 帖子举报请求和提交结果的契约分组，表达同一次举报提交的输入与输出。
 * 本类仅组织相关 DTO 类型，不作为请求或响应实例，也不代表领域聚合。
 */
public final class ReportDTO {
    private ReportDTO() {
    }

    /**
     * 提交帖子举报。
     */
    public record ReportRequestDTO(String postId, String reason, String type, List<String> images) {
    }

    /**
     * 举报提交结果。
     */
    public record ReportResponseDTO(Boolean created) {
    }
}
