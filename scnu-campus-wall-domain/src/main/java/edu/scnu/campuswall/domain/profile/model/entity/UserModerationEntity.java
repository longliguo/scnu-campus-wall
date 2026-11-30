package edu.scnu.campuswall.domain.profile.model.entity;

import java.time.Instant;

public record UserModerationEntity(String id, String userCode, String nickname, boolean banned, Instant createdAt) {}
