package edu.scnu.campuswall.domain.post.model.entity;

import edu.scnu.campuswall.types.exception.BusinessException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CommentEntity(String id, String postId, String authorId, String parentId, String replyToId, String content,
                            List<String> images, Instant createdAt) {
    private static final int MAX_CONTENT_LENGTH = 500;
    private static final int MAX_IMAGES = 1;

    public CommentEntity {
        images = List.copyOf(images);
    }

    /** 创建评论时检查内容规则，恢复已有评论不重复执行创建规则。 */
    public static CommentEntity create(String postId, String user, String parentId, String replyToId,
                                        String content, List<String> images) {
        List<String> attachments = images == null ? List.of() : images;
        if (attachments.stream().anyMatch((String id) -> id == null || id.isBlank())) {
            throw BusinessException.invalid("图片必须先上传");
        }
        if (attachments.size() > MAX_IMAGES) throw BusinessException.invalid("每条评论最多添加一张图片");
        String body = content == null ? "" : content.strip();
        if (body.length() > MAX_CONTENT_LENGTH || (body.isEmpty() && attachments.isEmpty())) {
            throw BusinessException.invalid("请填写 500 字以内的评论或添加图片");
        }
        return new CommentEntity(UUID.randomUUID().toString(), postId, user, parentId, replyToId,
                body, attachments, Instant.now());
    }
}
