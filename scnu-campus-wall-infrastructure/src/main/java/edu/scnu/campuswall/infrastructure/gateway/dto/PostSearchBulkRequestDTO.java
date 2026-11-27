package edu.scnu.campuswall.infrastructure.gateway.dto;

import java.util.Map;

/** ES Bulk 单项请求，taskId 仅用于本地关联结果。 */
public record PostSearchBulkRequestDTO(Long taskId, String postId, Map<String, Object> document) {
}
