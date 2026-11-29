package edu.scnu.campuswall.domain.post.service.impl;

import edu.scnu.campuswall.types.paging.Pagination;
import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.adapter.port.IPostSearchPort;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchHitEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;
import edu.scnu.campuswall.domain.post.service.IPostQueryService;
import edu.scnu.campuswall.domain.post.exception.SearchUnavailableException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 保持搜索顺序，过滤已失效命中，并在有界预算内补足当前页。 */
@Service
public class PostQueryServiceImpl implements IPostQueryService {
    private static final int MAX_SEARCH_BATCHES = 10;
    private static final long SEARCH_BUDGET_NANOS = Duration.ofSeconds(3).toNanos();
    private final IPostRepository posts;
    private final IPostSearchPort search;

    public PostQueryServiceImpl(IPostRepository posts, IPostSearchPort search) {
        this.posts = posts;
        this.search = search;
    }

    @Override
    public PageVO<PostAggregate> list(CategoryEnumVO category, String keyword, String author,
                                      int page, int size, PagePositionVO cursor) {
        long offset = Pagination.offset(page, size);
        if (keyword == null || keyword.isEmpty()) {
            return posts.list(category, author, page, size, cursor);
        }
        if (cursor == null && offset + size + 1 > 10000) {
            throw BusinessException.invalid("深分页请使用上一页返回的游标");
        }
        ArrayList<PostAggregate> items = new ArrayList<PostAggregate>(size + 1);
        PagePositionVO position = cursor;
        PagePositionVO next = null;
        long started = System.nanoTime();
        for (int batch = 0; items.size() <= size; batch++) {
            if (batch >= MAX_SEARCH_BATCHES || System.nanoTime() - started >= SEARCH_BUDGET_NANOS) {
                throw new SearchUnavailableException("帖子搜索暂不可用，请稍后重试");
            }
            List<PostSearchHitEntity> hits = search.search(keyword, category == null ? null : category.code(), author,
                    position == null ? offset : 0L, size + 1, position);
            if (hits.isEmpty()) break;
            Map<String, PostAggregate> current = posts.listVisible(hits.stream().map(PostSearchHitEntity::id).toList(),
                    category, author).stream().collect(Collectors.toMap(PostAggregate::id, Function.identity(),
                    (PostAggregate first, PostAggregate ignored) -> first));
            for (PostSearchHitEntity hit : hits) {
                PostAggregate post = current.get(hit.id());
                if (post != null) {
                    items.add(post);
                    if (items.size() == size) next = hit.cursor();
                    if (items.size() > size) break;
                }
            }
            position = hits.get(hits.size() - 1).cursor();
            if (hits.size() < size + 1) break;
        }
        boolean more = items.size() > size;
        return new PageVO<PostAggregate>(items.subList(0, Math.min(size, items.size())), more,
                more ? next : null);
    }
}
