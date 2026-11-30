package edu.scnu.campuswall.domain.post.model.entity;

import java.time.Instant;
import java.util.List;

public record ReportEntity(String id, String postId, String reporterId, String type, String reason,
        List<String> images, String status, String processedBy, Instant processedAt, String processingReason, Instant createdAt) {
    public ReportEntity { images = List.copyOf(images); }
}
