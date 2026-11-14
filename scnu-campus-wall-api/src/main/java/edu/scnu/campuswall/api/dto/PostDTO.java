package edu.scnu.campuswall.api.dto;

import java.time.Instant;
import java.util.List;

public record PostDTO(String id, String authorId, String author, String avatar, String category, String categoryLabel,
                      String content, List<String> images, String contactType, String contactAccount, boolean pinned,
                      Instant createdAt, long views, int likes, int comments, boolean liked, boolean favorited,
                      boolean authorVerified) {
    public record CategoryDTO(String code, String label) {}
    public record PublishRequestDTO(String category, String content, List<String> images,
                                    String contactType, String contactAccount) {}
    public record MediaResponseDTO(String url) {}
}
