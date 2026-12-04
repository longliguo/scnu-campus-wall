package edu.scnu.campuswall.api.dto.user;

import java.time.Instant;
import java.util.List;

public record AuditRecordDTO(String id, String scene, String authorId, String text, List<String> images,
        String status, String reason, String resourceId, Instant createdAt, String source) {
    public AuditRecordDTO { images = List.copyOf(images); }
}
