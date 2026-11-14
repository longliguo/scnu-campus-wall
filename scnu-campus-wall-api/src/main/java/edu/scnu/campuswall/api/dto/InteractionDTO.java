package edu.scnu.campuswall.api.dto;

import java.time.Instant;
import java.util.List;

public final class InteractionDTO {
    private InteractionDTO() {}

    public record ToggleRequestDTO(Boolean active) {}
    public record ReactionResponseDTO(int likes, int comments, boolean liked, boolean favorited) {}
    public record CommentReactionResponseDTO(int likes, boolean liked) {}
    public record CommentRequestDTO(String content, String parentId, List<String> images) {}
    public record CommentResponseDTO(String id, String parentId, String author, String avatar, String content,
                                     List<String> images, Instant createdAt, int likes, boolean liked,
                                     List<CommentResponseDTO> replies, boolean postAuthor, String replyToAuthor,
                                     boolean replyToPostAuthor, boolean authorVerified, boolean replyToVerified) {}
    public record ReportRequestDTO(String postId, String reason, String type, List<String> images) {}
    public record ReportResponseDTO(boolean created) {}
    public record FeedbackRequestDTO(String content) {}
    public record MarkNoticesReadRequestDTO(String type, String throughId) {}
    public record NotificationResponseDTO(String id, String type, String actor, String avatar, String postId,
                                          String commentId, String postPreview, boolean postAvailable,
                                          String content, Instant createdAt, boolean actorVerified) {}
}
