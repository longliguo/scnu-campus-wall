package edu.scnu.campuswall.domain.notification.model.entity;

import java.time.Instant;

public record NotificationEntity(String id, String recipient, String actor, String type, String postId,
                                 String commentId, String content, Instant createdAt) {}
