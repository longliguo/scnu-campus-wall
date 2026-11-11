package edu.scnu.campuswall.domain.notification.model.entity;

import java.time.Instant;

public record NotificationEntity(long id, String recipient, String actor, String type, long postId,
                                 Long commentId, String content, Instant createdAt) {}
