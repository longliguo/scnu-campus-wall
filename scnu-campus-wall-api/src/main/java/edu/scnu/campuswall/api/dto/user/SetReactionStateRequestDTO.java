package edu.scnu.campuswall.api.dto.user;

/**
 * 设置点赞或收藏的目标状态。
 */
public record SetReactionStateRequestDTO(Boolean active) {
}
