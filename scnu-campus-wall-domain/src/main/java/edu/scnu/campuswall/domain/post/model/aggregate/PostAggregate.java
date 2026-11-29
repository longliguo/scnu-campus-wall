package edu.scnu.campuswall.domain.post.model.aggregate;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PostAggregate(String id, String authorId, CategoryEnumVO category, String content,
                            List<String> images, String contactType, String contactAccount,
                            boolean pinned, long pinOrder, Instant createdAt, long views, boolean removed) {
    private static final int MAX_CONTENT_LENGTH = 2000;
    private static final int MAX_IMAGES = 9;

    public PostAggregate {
        images = List.copyOf(images);
    }

    /**
     * 发布入口校验新帖规则；持久化恢复仍使用完整构造方法。
     */
    public static PostAggregate publish(String user, String category, String body, List<String> images,
                                        String contactType, String contactAccount) {
        String content = body == null ? "" : body.strip();
        if (content.isBlank() || content.length() > MAX_CONTENT_LENGTH) {
            throw BusinessException.invalid("正文应为 1 至 2000 个字符");
        }
        CategoryEnumVO selected = CategoryEnumVO.of(category);
        if (!selected.publishable()) throw BusinessException.invalid("该专题只展示活动内容");
        List<String> attachments = images == null ? List.of() : images;
        if (attachments.stream().anyMatch((String id) -> id == null || id.isBlank())) {
            throw BusinessException.invalid("图片必须先上传");
        }
        if (attachments.size() > MAX_IMAGES) throw BusinessException.invalid("每帖最多添加 9 张图片");
        String type = contactType == null ? "" : contactType.strip();
        String account = contactAccount == null ? "" : contactAccount.strip();
        if (!validContact(type, account)) throw BusinessException.invalid("请输入有效的微信或 QQ 联系方式");
        return new PostAggregate(UUID.randomUUID().toString(), user, selected, content,
                attachments, type, account, false, 0, Instant.now(), 0, false);
    }

    public String visibleContactAccount(String viewer, boolean detail) {
        return detail && viewer != null ? contactAccount : "";
    }

    public PostAggregate viewed() {
        if (removed) throw BusinessException.missing("帖子不存在");
        return new PostAggregate(id, authorId, category, content, images, contactType, contactAccount,
                pinned, pinOrder, createdAt, views + 1, removed);
    }

    public PostAggregate remove(String user) {
        if (!authorId.equals(user)) {
            throw new BusinessException(BusinessException.Kind.FORBIDDEN, "只能删除自己发布的帖子");
        }
        if (removed) return this;
        return new PostAggregate(id, authorId, category, content, images, contactType, contactAccount,
                pinned, pinOrder, createdAt, views, true);
    }

    private static boolean validContact(String type, String account) {
        return switch (type) {
            case "" -> account.isEmpty();
            case "wechat" -> account.matches("[a-zA-Z0-9_-]{4,32}");
            case "qq" -> account.matches("[0-9]{5,15}");
            default -> false;
        };
    }
}
