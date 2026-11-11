package edu.scnu.campuswall.domain.post.service;

import edu.scnu.campuswall.domain.community.model.CommunityException;
import edu.scnu.campuswall.domain.community.model.PageVO;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryEnumVO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@Profile("local")
public class PostService {
    private static final Comparator<PostAggregate> NEWEST = Comparator.comparingLong(PostAggregate::id).reversed();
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
        var selected = CategoryEnumVO.of(category);
        if (!selected.publishable()) throw CommunityException.invalid("该专题只展示活动内容");
        List<String> attachments = images == null ? List.of() : images;
        if (attachments.size() > 9) throw CommunityException.invalid("每帖最多添加 9 张图片");
        attachments.forEach(url -> media.requireOwner(url, user));
        String type = contactType == null ? "" : contactType.strip();
        String account = contactAccount == null ? "" : contactAccount.strip();
        if (!validContact(type, account)) throw CommunityException.invalid("请输入有效的微信或 QQ 联系方式");
        var post = new PostAggregate(posts.nextId(), user, selected, content,
                attachments, type, account, false, Instant.now(), 0, false);
        posts.save(post);
        return post;
    }

    public PageVO<PostAggregate> list(String category, String keyword, String author, int page, int size) {
        CategoryEnumVO selected = category == null || category.isBlank() ? null : CategoryEnumVO.of(category);
        String query = keyword == null ? "" : keyword.strip().toLowerCase(Locale.ROOT);
        return PageVO.slice(posts.findAll().stream()
                .filter(post -> !post.removed())
                .filter(post -> selected == null || selected == post.category())
                .filter(post -> author == null || author.equals(post.authorId()))
                .filter(post -> post.content().toLowerCase(Locale.ROOT).contains(query))
                .sorted(Comparator.comparing(PostAggregate::pinned).reversed().thenComparing(NEWEST))
                .toList(), page, size);
    }

    public PageVO<PostAggregate> hot(int page, int size) {
        return PageVO.slice(posts.findAll().stream()
                .filter(post -> !post.removed())
                .sorted(Comparator.comparingLong(PostAggregate::views).reversed().thenComparing(NEWEST))
                .toList(), page, size);
    }

    public PostAggregate get(long id) {
        return find(id).orElseThrow(() -> CommunityException.missing("帖子不存在"));
    }

    public Optional<PostAggregate> find(long id) {
        return posts.find(id).filter(post -> !post.removed());
    }

    public PostAggregate view(long id) {
        return posts.update(id, post -> post.removed() ? post : post.viewed())
                .filter(post -> !post.removed())
                .orElseThrow(() -> CommunityException.missing("帖子不存在"));
    }

    public void remove(long id, String user) {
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
