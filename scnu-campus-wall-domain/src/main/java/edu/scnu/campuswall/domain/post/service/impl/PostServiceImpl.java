package edu.scnu.campuswall.domain.post.service.impl;

import edu.scnu.campuswall.domain.post.service.IMediaService;
import edu.scnu.campuswall.domain.post.service.IPostQueryService;
import edu.scnu.campuswall.domain.post.service.IPostService;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class PostServiceImpl implements IPostService {
    private static final int MIN_SEARCH_LENGTH = 2;

    private final IPostRepository posts;
    private final IMediaService media;
    private final IPostQueryService queryService;

    public PostServiceImpl(IPostRepository posts, IMediaService media, IPostQueryService queryService) {
        this.posts = posts;
        this.media = media;
        this.queryService = queryService;
    }

    @Override
    public PostAggregate publish(String user, String category, String body, List<String> images,
                                 String contactType, String contactAccount) {
        PostAggregate post = PostAggregate.publish(user, category, body, images, contactType, contactAccount);
        post.images().forEach((String id) -> media.requireOwner(id, user));
        return posts.insert(post);
    }

    @Override
    public PageVO<PostAggregate> list(String category, String keyword, String author, int page, int size, PagePositionVO cursor) {
        CategoryEnumVO selected = category == null || category.isBlank() ? null : CategoryEnumVO.of(category);
        String query = keyword == null ? "" : keyword.strip().toLowerCase(Locale.ROOT);
        if (!query.isEmpty() && query.codePointCount(0, query.length()) < MIN_SEARCH_LENGTH) {
            throw BusinessException.invalid("请输入至少 2 个字符");
        }
        return queryService.list(selected, query, author, page, size, cursor);
    }

    @Override
    public PageVO<PostAggregate> hot(int page, int size) {
        return posts.hot(page, size);
    }

    @Override
    public PostAggregate lock(String id) {
        return posts.lock(id).filter((PostAggregate post) -> !post.removed())
                .orElseThrow(() -> BusinessException.missing("帖子不存在"));
    }

    @Override
    public PostAggregate get(String id) {
        return find(id).orElseThrow(() -> BusinessException.missing("帖子不存在"));
    }

    @Override
    public PageVO<PostAggregate> favorites(String user, int page, int size, PagePositionVO cursor) {
        return posts.favorites(user, page, size, cursor);
    }

    @Override
    public List<PostAggregate> findMany(List<String> ids) {
        return ids.isEmpty() ? List.of() : posts.listVisible(ids, null, null);
    }

    @Override
    public Optional<PostAggregate> find(String id) {
        return posts.find(id).filter((PostAggregate post) -> !post.removed());
    }

    @Override
    public PostAggregate view(String id) {
        return posts.view(id)
                .filter((PostAggregate post) -> !post.removed())
                .orElseThrow(() -> BusinessException.missing("帖子不存在"));
    }

    @Override
    public void remove(String id, String user) {
        posts.remove(id, user)
                .orElseThrow(() -> BusinessException.missing("帖子不存在"));
    }

}
