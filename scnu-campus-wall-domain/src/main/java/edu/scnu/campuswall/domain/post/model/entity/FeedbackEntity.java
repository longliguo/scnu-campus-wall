package edu.scnu.campuswall.domain.post.model.entity;

import java.time.Instant;

public record FeedbackEntity(String id, String userId, String content, String status,
                             String processedBy, Instant updatedAt, String processingRemark, Instant createdAt) {}
