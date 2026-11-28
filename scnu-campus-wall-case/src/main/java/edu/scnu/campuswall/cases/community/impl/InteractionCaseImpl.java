package edu.scnu.campuswall.cases.community.impl;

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
    private final IPostService posts;
    private final IInteractionService interactions;
    private final INotificationService notifications;

    public InteractionCaseImpl(IPostService posts, IInteractionService interactions, INotificationService notifications) {
        this.posts = posts;
        this.interactions = interactions;
        this.notifications = notifications;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InteractionVO like(String postId, String user, boolean active) {
        PostAggregate post = posts.get(postId);
        if (interactions.like(postId, user, active)) {
            notifications.like(post.authorId(), user, postId, null, "", active);
        }
        return interactions.status(postId, user);
    }

    @Override
    public InteractionVO favorite(String postId, String user, boolean active) {
        posts.get(postId);
        interactions.favorite(postId, user, active);
        return interactions.status(postId, user);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CommentReactionVO likeComment(String postId, String commentId, String user, boolean active) {
        posts.get(postId);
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
        PostAggregate post = posts.get(postId);
        IInteractionService.AddedComment added = interactions.comment(postId, user, parentId, content, images);
        CommentEntity comment = added.comment();
        String recipient = added.replyTo() == null ? post.authorId() : added.replyTo();
        notifications.comment(recipient, user, postId, comment.id(),
                comment.content().isEmpty() ? "[图片]" : comment.content());
        return comment;
    }

    @Override
    public void removePost(String postId, String user) {
        posts.remove(postId, user);
    }
}
