package edu.scnu.campuswall.cases.community.impl;
import edu.scnu.campuswall.cases.community.ICommunityViewCase;
import edu.scnu.campuswall.cases.community.model.CommentView;
import edu.scnu.campuswall.cases.community.model.NotificationView;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.CommentThreadVO;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.domain.post.service.IInteractionService;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import edu.scnu.campuswall.domain.profile.service.IProfileService;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import edu.scnu.campuswall.domain.notification.service.INotificationService;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.exception.BusinessException;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.stream.Collectors;
@Service
public class CommunityViewCaseImpl implements ICommunityViewCase {
    private final IPostService posts;
    private final IInteractionService interactions;
    private final IProfileService profiles;
    private final INotificationService notices;
    public CommunityViewCaseImpl(IPostService posts, IInteractionService interactions, IProfileService profiles, INotificationService notices) {
        this.posts = posts; this.interactions = interactions; this.profiles = profiles; this.notices = notices;
    }
    @Override
    public PageVO<CommentView> comments(String postId, String viewer, String sort, int page, int size, PagePositionVO cursor) {
        String author = posts.get(postId).authorId();
        PageVO<CommentThreadVO> source = interactions.list(postId, sort, page, size, cursor);
        return assemble(source, viewer, author);
    }
    @Override
    public CommentView thread(String postId, String commentId, String viewer) {
        String author = posts.get(postId).authorId();
        CommentEntity target = interactions.requireComment(postId, commentId);
        CommentEntity root = target.parentId() == null ? target : interactions.requireComment(postId, target.parentId());
        PageVO<CommentEntity> replies = interactions.replies(postId, root.id(), CommentThreadVO.PREVIEW_SIZE, null);
        return assemble(new PageVO<>(List.of(new CommentThreadVO(root, replies.items(), replies.hasMore(), replies.nextCursor())), false), viewer, author).items().get(0);
    }
    @Override
    public PageVO<CommentView> replies(String postId, String rootId, String viewer, int size, PagePositionVO cursor) {
        String author = posts.get(postId).authorId();
        return simple(interactions.replies(postId, rootId, size, cursor), viewer, author);
    }
    @Override
    public CommentView comment(CommentEntity comment, String viewer) {
        return simple(new PageVO<>(List.of(comment), false), viewer, posts.get(comment.postId()).authorId()).items().get(0);
    }
    private PageVO<CommentView> simple(PageVO<CommentEntity> source, String viewer, String author) {
        List<CommentThreadVO> threads = source.items().stream().map((CommentEntity item) -> new CommentThreadVO(item, List.of(), false, null)).toList();
        return assemble(new PageVO<>(threads, source.hasMore(), source.nextCursor()), viewer, author);
    }
    private PageVO<CommentView> assemble(PageVO<CommentThreadVO> source, String viewer, String postAuthor) {
        if (source.items().isEmpty()) return new PageVO<>(List.of(), source.hasMore(), source.nextCursor());
        List<CommentEntity> selected = new ArrayList<CommentEntity>();
        for (CommentThreadVO thread : source.items()) { selected.add(thread.root()); selected.addAll(thread.replies()); }
        Map<String, CommentEntity> comments = selected.stream().collect(Collectors.toMap(CommentEntity::id, (CommentEntity c) -> c, (CommentEntity first, CommentEntity ignored) -> first));
        List<String> missing = selected.stream().filter((CommentEntity c) -> c.replyToId() != null && !c.replyToId().equals(c.parentId()))
                .map(CommentEntity::replyToId).distinct().filter((String id) -> !comments.containsKey(id)).toList();
        if (!missing.isEmpty()) for (CommentEntity comment : interactions.findComments(missing)) comments.put(comment.id(), comment);
        List<String> authors = comments.values().stream().map(CommentEntity::authorId).distinct().toList();
        Map<String, ProfileEntity> people = profiles.getMany(authors);
        Map<String, CommentReactionVO> reactions = interactions.commentReactions(selected.stream().map(CommentEntity::id).toList(), viewer);
        List<CommentView> result = source.items().stream().map((CommentThreadVO thread) -> {
            List<CommentView> replies = thread.replies().stream().map((CommentEntity c) -> view(c, postAuthor, comments, people, reactions, List.of(), false, null)).toList();
            return view(thread.root(), postAuthor, comments, people, reactions, replies, thread.repliesHasMore(), thread.repliesNextCursor());
        }).toList();
        return new PageVO<>(result, source.hasMore(), source.nextCursor());
    }
    private CommentView view(CommentEntity c, String postAuthor, Map<String, CommentEntity> comments,
            Map<String, ProfileEntity> people, Map<String, CommentReactionVO> reactions, List<CommentView> replies, boolean more, PagePositionVO cursor) {
        CommentEntity reply = c.replyToId() != null && !c.replyToId().equals(c.parentId()) ? comments.get(c.replyToId()) : null;
        if (c.replyToId() != null && !c.replyToId().equals(c.parentId()) && (reply == null || !c.postId().equals(reply.postId()))) {
            throw BusinessException.missing("评论不存在");
        }
        return new CommentView(c, requireProfile(people, c.authorId()), reactions.get(c.id()), postAuthor.equals(c.authorId()),
                reply == null ? null : requireProfile(people, reply.authorId()), reply != null && postAuthor.equals(reply.authorId()), replies, more, cursor);
    }
    private ProfileEntity requireProfile(Map<String, ProfileEntity> people, String id) {
        ProfileEntity profile = people.get(id);
        if (profile == null) throw BusinessException.missing("用户不存在");
        return profile;
    }
    @Override
    public PageVO<NotificationView> notifications(String user, String type, boolean unreadOnly, int page, int size, PagePositionVO cursor) {
        PageVO<NotificationEntity> source = notices.list(user, type, unreadOnly, page, size, cursor);
        if (source.items().isEmpty()) return new PageVO<>(List.of(), source.hasMore(), source.nextCursor());
        Map<String, ProfileEntity> actors = profiles.getMany(source.items().stream().map(NotificationEntity::actor).distinct().toList());
        Map<String, PostAggregate> targets = posts.findMany(source.items().stream().map(NotificationEntity::postId).distinct().toList())
                .stream().collect(Collectors.toMap(PostAggregate::id, (PostAggregate p) -> p, (PostAggregate first, PostAggregate ignored) -> first));
        return new PageVO<>(source.items().stream().map((NotificationEntity e) -> new NotificationView(e, requireProfile(actors, e.actor()), targets.get(e.postId()))).toList(), source.hasMore(), source.nextCursor());
    }
}
