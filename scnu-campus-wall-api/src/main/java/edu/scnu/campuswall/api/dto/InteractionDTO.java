package edu.scnu.campuswall.api.dto;

import java.time.Instant;
import java.util.List;

public final class InteractionDTO {
    private InteractionDTO() {}

    public record ToggleRequestDTO(Boolean active) {}
    public record ReactionResponseDTO(int likes, int comments, boolean liked, boolean favorited) {}
    public record CommentReactionResponseDTO(int likes, boolean liked) {}
    public record CommentRequestDTO(String content, Long parentId, List<String> images) {}
    public record CommentResponseDTO(long id, Long parentId, String author, String avatar, String content,
                                     List<String> images, Instant createdAt, int likes, boolean liked,
                                     List<CommentResponseDTO> replies) {}
    public record ReportRequestDTO(long postId, String reason, String type, List<String> images) {}
    public record ReportResponseDTO(boolean created) {}
    public record FeedbackRequestDTO(String content) {}
    public record NotificationResponseDTO(long id, String type, String actor, String avatar, long postId,
                                          Long commentId, String postPreview, boolean postAvailable,
                                          String content, Instant createdAt) {}
}
