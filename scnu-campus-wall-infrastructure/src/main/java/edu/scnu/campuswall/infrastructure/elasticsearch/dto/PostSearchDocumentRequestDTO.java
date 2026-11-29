package edu.scnu.campuswall.infrastructure.elasticsearch.dto;

/** 固定的 ES 帖子文档结构，由 ES 客户端转换为远端字段名。 */
public record PostSearchDocumentRequestDTO(String postId, String authorId, String content, String category,
        Integer pinned, Long pinOrder, String createTime, Boolean removed) {}
