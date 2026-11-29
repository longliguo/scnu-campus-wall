package edu.scnu.campuswall.infrastructure.elasticsearch.dto;

/** ES Bulk 单项结果，不携带 ES 原始错误内容。 */
public record PostSearchBulkResponseDTO(Long taskId, Boolean success, String errorReason) {
}
