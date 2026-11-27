package edu.scnu.campuswall.infrastructure.gateway.dto;

/** ES Bulk 单项结果，不携带 ES 原始错误内容。 */
public record PostSearchBulkResultDTO(Long taskId, Boolean success, String errorReason) {
}
