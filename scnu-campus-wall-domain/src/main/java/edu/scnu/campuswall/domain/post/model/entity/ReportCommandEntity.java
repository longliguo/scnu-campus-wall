package edu.scnu.campuswall.domain.post.model.entity;

import edu.scnu.campuswall.types.exception.BusinessException;
import java.util.List;

/** 一次举报的输入；不承担举报记录的生命周期。 */
public record ReportCommandEntity(String postId, String userId, String type, String reason, List<String> images) {
    private static final int MAX_TYPE_LENGTH = 30;
    private static final int MAX_REASON_LENGTH = 200;
    private static final int MAX_IMAGES = 3;

    public ReportCommandEntity {
        type = type == null ? "其他原因" : requireText(type, MAX_TYPE_LENGTH, "举报类型");
        reason = requireText(reason, MAX_REASON_LENGTH, "举报描述");
        if (images != null && images.stream().anyMatch((String id) -> id == null || id.isBlank())) {
            throw BusinessException.invalid("图片必须先上传");
        }
        images = images == null ? List.of() : List.copyOf(images);
        if (images.size() > MAX_IMAGES) throw BusinessException.invalid("举报最多添加三张图片");
    }

    private static String requireText(String value, int limit, String label) {
        String text = value == null ? "" : value.strip();
        if (text.isEmpty() || text.length() > limit) {
            throw BusinessException.invalid(label + "应为 1 至 " + limit + " 个字符");
        }
        return text;
    }
}
