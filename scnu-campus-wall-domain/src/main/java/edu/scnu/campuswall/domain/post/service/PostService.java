package edu.scnu.campuswall.domain.post.service;

import edu.scnu.campuswall.domain.community.model.CommunityException;
import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.domain.community.model.PageVO;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
@Profile({"local", "test-memory"})
public class PostService {
    private final IPostRepository posts;
    private final MediaService media;

    public PostService(IPostRepository posts, MediaService media) {
        this.posts = posts;
        this.media = media;
    }

    public PostAggregate publish(String user, String category, String body, List<String> images,
                                 String contactType, String contactAccount) {
        String content = body == null ? "" : body.strip();
        if (content.isBlank() || content.length() > 2000) {
            throw CommunityException.invalid("正文应为 1 至 2000 个字符");
        }
        CategoryEnumVO selected = CategoryEnumVO.of(category);
        if (!selected.publishable()) throw CommunityException.invalid("该专题只展示活动内容");
        List<String> attachments = images == null ? List.of() : images;
        if (attachments.size() > 9) throw CommunityException.invalid("每帖最多添加 9 张图片");
        attachments.forEach(url -> media.requireOwner(url, user));
        String type = contactType == null ? "" : contactType.strip();
        String account = contactAccount == null ? "" : contactAccount.strip();
        if (!validContact(type, account)) throw CommunityException.invalid("请输入有效的微信或 QQ 联系方式");
        return posts.insert(new PostAggregate(UUID.randomUUID().toString(), user, selected, content,
                attachments, type, account, false, 0, Instant.now(), 0, false));
    }

    public PageVO<PostAggregate> list(String category, String keyword, String author, int page, int size, PageCursor cursor) {
        CategoryEnumVO selected = category == null || category.isBlank() ? null : CategoryEnumVO.of(category);
        String query = keyword == null ? "" : keyword.strip().toLowerCase(Locale.ROOT);
        if (!query.isEmpty() && query.codePointCount(0, query.length()) < 2) {
            throw CommunityException.invalid("请输入至少 2 个字符");
        }
        return posts.list(selected, query, author, page, size, cursor);
    }

    public PageVO<PostAggregate> hot(int page, int size) {
        return posts.hot(page, size);
    }

    public PostAggregate get(String id) {
        return find(id).orElseThrow(() -> CommunityException.missing("帖子不存在"));
    }

    public PageVO<PostAggregate> favorites(String user, int page, int size, PageCursor cursor) {
        return posts.favorites(user, page, size, cursor);
    }

    public Optional<PostAggregate> find(String id) {
        return posts.find(id).filter(post -> !post.removed());
    }

    public PostAggregate view(String id) {
        return posts.update(id, post -> post.removed() ? post : post.viewed())
                .filter(post -> !post.removed())
                .orElseThrow(() -> CommunityException.missing("帖子不存在"));
    }

    public void remove(String id, String user) {
        posts.update(id, post -> post.remove(user))
                .orElseThrow(() -> CommunityException.missing("帖子不存在"));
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
