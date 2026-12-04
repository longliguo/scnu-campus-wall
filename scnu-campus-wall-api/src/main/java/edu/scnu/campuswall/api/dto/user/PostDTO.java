package edu.scnu.campuswall.api.dto.user;

import java.time.Instant;
import java.util.List;

/**
 * 帖子发布、分类选择、展示和帖子互动结果的契约分组，均围绕帖子资源。
 * 本类仅组织相关 DTO 类型，不作为请求或响应实例，也不代表领域聚合。
 */
public final class PostDTO {
    private PostDTO() {
    }

    /**
     * 发布帖子的输入数据。
     */
    public record PublishPostRequestDTO(String category, String content, List<String> images, String contactType,
                                        String contactAccount) {
    }

    /**
     * 帖子列表和详情展示数据。
     */
    public record PostResponseDTO(String id, String authorId, String author, String avatar, String category,
                                  String categoryLabel, String content, List<String> images, String contactType,
                                  String contactAccount, Boolean pinned, Instant createdAt, Long views, Integer likes,
                                  Integer comments, Boolean liked, Boolean favorited, Boolean authorVerified) {
    }

    /**
     * 未删除的帖子分类及用户发布资格。
     */
    public record PostCategoryResponseDTO(String code, String label, boolean publishable) {
    }

    /**
     * 帖子互动计数和当前用户状态。
     */
    public record PostReactionResponseDTO(Integer likes, Integer comments, Boolean liked, Boolean favorited) {
    }
}
