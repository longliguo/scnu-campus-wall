package edu.scnu.campuswall.infrastructure.gateway.dto;

/** ES 命中及四个稳定排序值。 */
public record PostSearchHitResponseDTO(String postId, Integer pinned, Long rank, String time) {
}
