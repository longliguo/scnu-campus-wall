package edu.scnu.campuswall.api.dto.user;

import java.time.Instant;
import java.util.List;

/**
 * 评论创建、回复展示和评论点赞结果的契约分组，统一表达评论线程及其互动。
 * 本类仅组织相关 DTO 类型，不作为请求或响应实例，也不代表领域聚合。
 */
public final class CommentDTO {
    private CommentDTO() {
    }

    /**
     * 发表评论；replyToCommentId 为直接回复目标，直接评论帖子时为空。
     */
    public record CommentRequestDTO(String content, String replyToCommentId, List<String> images) {
    }

    /**
     * 评论展示数据；rootCommentId 为所属根评论 ID，根评论自身为空。
     */
    public record CommentResponseDTO(String id, String rootCommentId, String author, String avatar, String content,
                                     List<String> images, Instant createdAt, Integer likes, Boolean liked,
                                     List<CommentResponseDTO> replies, Boolean postAuthor, String replyToAuthor,
                                     Boolean replyToPostAuthor, Boolean authorVerified, Boolean replyToVerified,
                                     Boolean repliesHasMore, String repliesNextCursor) {
    }

    /**
     * 评论点赞计数和当前用户状态。
     */
    public record CommentReactionResponseDTO(Integer likes, Boolean liked) {
    }
}
