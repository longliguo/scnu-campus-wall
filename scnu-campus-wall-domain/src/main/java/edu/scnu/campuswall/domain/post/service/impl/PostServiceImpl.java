package edu.scnu.campuswall.domain.post.service.impl;

import edu.scnu.campuswall.domain.post.service.IMediaService;
import edu.scnu.campuswall.domain.post.service.ICategoryService;
import edu.scnu.campuswall.domain.post.service.IPostQueryService;
import edu.scnu.campuswall.domain.post.service.IPostService;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryVO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class PostServiceImpl implements IPostService {
    private static final int MIN_SEARCH_LENGTH = 2;
    private static final int MAX_SEARCH_LENGTH = 60;

    private final IPostRepository posts;
    private final IMediaService media;
    private final ICategoryService categories;
    private final IPostQueryService queryService;
    private final edu.scnu.campuswall.domain.audit.service.IAuditService audits;

    public PostServiceImpl(IPostRepository posts, IMediaService media, IPostQueryService queryService, ICategoryService categories,
            edu.scnu.campuswall.domain.audit.service.IAuditService audits) {
        this.audits = audits;
        this.categories = categories;
        this.posts = posts;
        this.media = media;
        this.queryService = queryService;
    }

    @Override
    public PostAggregate publish(String user, String category, String body, List<String> images,
                                 String contactType, String contactAccount) {
        PostAggregate post = PostAggregate.publish(user, categories.require(category), body, images, contactType, contactAccount);
        return submit(post);
    }

    @Override
    public PostAggregate submit(PostAggregate post) {
        post.images().forEach((String id) -> media.requireOwner(id, post.authorId()));
        return posts.insert(post);
    }

    @Override
    public PageVO<PostAggregate> list(String category, String keyword, String author, int page, int size, PagePositionVO cursor) {
        CategoryVO selected = category == null || category.isBlank() ? null : categories.require(category);
        String query = keyword == null ? "" : keyword.strip();
        if (query.length() > MAX_SEARCH_LENGTH) {
            throw BusinessException.invalid("搜索条件最多 60 个字符");
        }
        if (!query.isEmpty() && query.codePointCount(0, query.length()) < MIN_SEARCH_LENGTH) {
            throw BusinessException.invalid("请输入至少 2 个字符");
        }
        return queryService.list(selected, query.toLowerCase(Locale.ROOT), author, page, size, cursor);
    }

    @Override
    public PageVO<PostAggregate> hot(int page, int size) {
        return posts.hot(page, size);
    }

    @Override
    public PostAggregate lock(String id) {
        requirePublic(id);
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
        if (!audits.isPublicPost(id)) return Optional.empty();
        return posts.find(id).filter((PostAggregate post) -> !post.removed());
    }

    @Override
    public PostAggregate view(String id) {
        requirePublic(id);
        return posts.view(id)
                .filter((PostAggregate post) -> !post.removed())
                .orElseThrow(() -> BusinessException.missing("帖子不存在"));
    }

    @Override
    public void remove(String id, String user) {
        // 旧版待审稿尚未创建帖子，列表中使用审核ID；撤回后不能继续审核或发布。
        if (audits.removeOwnPostDraft(id, user)) return;
        posts.remove(id, user)
                .orElseThrow(() -> BusinessException.missing("帖子不存在"));
    }

    private void requirePublic(String id) {
        if (!audits.isPublicPost(id)) throw BusinessException.missing("帖子不存在");
    }

}
