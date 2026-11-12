package edu.scnu.campuswall.domain.post.model.aggregate;

import edu.scnu.campuswall.domain.community.model.CommunityException;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;

import java.time.Instant;
import java.util.List;

public record PostAggregate(String id, String authorId, CategoryEnumVO category, String content,
                            List<String> images, String contactType, String contactAccount,
                            boolean pinned, long pinOrder, Instant createdAt, long views, boolean removed) {
    public PostAggregate {
        images = List.copyOf(images);
    }

    public PostAggregate viewed() {
        return new PostAggregate(id, authorId, category, content, images, contactType, contactAccount,
                pinned, pinOrder, createdAt, views + 1, removed);
    }

    public PostAggregate remove(String user) {
        if (!authorId.equals(user)) {
            throw new CommunityException(CommunityException.Kind.FORBIDDEN, "只能删除自己发布的帖子");
        }
        if (removed) return this;
        return new PostAggregate(id, authorId, category, content, images, contactType, contactAccount,
                pinned, pinOrder, createdAt, views, true);
    }
}
