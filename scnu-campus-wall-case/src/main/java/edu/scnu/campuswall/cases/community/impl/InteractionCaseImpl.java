package edu.scnu.campuswall.cases.community.impl;

import edu.scnu.campuswall.cases.community.IContentRemovalCase;

import edu.scnu.campuswall.cases.community.IInteractionCase;
import edu.scnu.campuswall.domain.notification.service.INotificationService;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.domain.post.service.IInteractionService;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class InteractionCaseImpl implements IInteractionCase {
    private final IContentRemovalCase removal;
    private final edu.scnu.campuswall.domain.profile.service.IProfileRemovalService profiles;
    private final IPostService posts;
    private final IInteractionService interactions;
    private final INotificationService notifications;

    public InteractionCaseImpl(IPostService posts, IInteractionService interactions, INotificationService notifications, IContentRemovalCase removal, edu.scnu.campuswall.domain.profile.service.IProfileRemovalService profiles) {
        this.profiles = profiles;
        this.removal = removal;
        this.posts = posts;
        this.interactions = interactions;
        this.notifications = notifications;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InteractionVO like(String postId, String user, boolean active) {
        PostAggregate post = lockPost(postId, user, null);
        if (interactions.like(postId, user, active)) {
            notifications.like(post.authorId(), user, postId, null, "", active);
        }
        return interactions.status(postId, user);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InteractionVO favorite(String postId, String user, boolean active) {
        lockPost(postId, user, null);
        interactions.favorite(postId, user, active);
        return interactions.status(postId, user);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CommentReactionVO likeComment(String postId, String commentId, String user, boolean active) {
        CommentEntity target = interactions.requireComment(postId, commentId);
        lockPost(postId, user, target.authorId());
        CommentEntity comment = interactions.requireComment(postId, commentId);
        if (interactions.likeComment(commentId, user, active)) {
            notifications.like(comment.authorId(), user, postId, commentId,
                    comment.content().isEmpty() ? "[图片]" : comment.content(), active);
        }
        return interactions.commentReaction(commentId, user);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CommentEntity comment(String postId, String user, String parentId, String content,
                                                List<String> images) {
        String recipient = parentId == null ? null : interactions.requireReplyTarget(postId, parentId).authorId();
        PostAggregate post = lockPost(postId, user, recipient);
        IInteractionService.AddedComment added = interactions.comment(postId, user, parentId, content, images);
        CommentEntity comment = added.comment();
        recipient = added.replyTo() == null ? post.authorId() : added.replyTo();
        notifications.comment(recipient, user, postId, comment.id(),
                comment.content().isEmpty() ? "[图片]" : comment.content());
        return comment;
    }

    @Override
    public void removePost(String postId, String user) {
        removal.removePost(postId, user);
    }
    private PostAggregate lockPost(String postId, String user, String recipient) {
        PostAggregate current = posts.get(postId);
        java.util.ArrayList<String> users = new java.util.ArrayList<String>(List.of(user, current.authorId()));
        if (recipient != null) users.add(recipient);
        profiles.lockUsers(users);
        return posts.lock(postId);
    }
}
