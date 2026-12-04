package edu.scnu.campuswall.test.support;

import edu.scnu.campuswall.domain.post.adapter.port.IPostSearchPort;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchHitEntity;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchSyncCommandEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryVO;
import edu.scnu.campuswall.domain.post.model.valobj.PostSearchSyncResultVO;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalPostRepository;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import java.util.Comparator;
import java.util.List;

/** 测试中的搜索出站替身，查询编排仍执行正式领域服务。 */
public class MemoryPostSearchPort implements IPostSearchPort {
    private final LocalPostRepository posts;

    public MemoryPostSearchPort(LocalPostRepository posts) { this.posts = posts; }

    @Override
    public List<PostSearchHitEntity> search(String keyword, String category, String author,
                                            long offset, int limit, PagePositionVO cursor) {
        return posts.matching(category == null ? null : new CategoryVO(category, "", true), keyword, author)
                .filter((PostAggregate post) -> cursor == null || position(post).compareTo(cursor) < 0)
                .sorted(Comparator.comparing(MemoryPostSearchPort::position).reversed())
                .skip(cursor == null ? offset : 0).limit(limit)
                .map((PostAggregate post) -> new PostSearchHitEntity(post.id(), position(post))).toList();
    }

    @Override
    public List<PostSearchSyncResultVO> write(List<PostSearchSyncCommandEntity> commands) {
        return commands.stream().map((PostSearchSyncCommandEntity command) ->
                new PostSearchSyncResultVO(command.taskId(), true, null)).toList();
    }

    private static PagePositionVO position(PostAggregate post) {
        return new PagePositionVO(post.pinned() ? 1 : 0, post.pinOrder(), post.createdAt(), post.id());
    }
}
