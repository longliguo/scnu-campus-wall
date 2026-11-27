package edu.scnu.campuswall.cases.community.impl;

import edu.scnu.campuswall.cases.community.IInteractionCase;
import edu.scnu.campuswall.domain.notification.service.NotificationService;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.domain.post.service.InteractionService;
import edu.scnu.campuswall.domain.post.service.PostService;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Profile({"local", "test-memory"})
public class InteractionCaseImpl implements IInteractionCase {
    private final PostService posts;
    private final InteractionService interactions;
    private final NotificationService notifications;

    public InteractionCaseImpl(PostService posts, InteractionService interactions, NotificationService notifications) {
        this.posts = posts;
        this.interactions = interactions;
        this.notifications = notifications;
    }

    @Override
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
    public CommentEntity comment(String postId, String user, String parentId, String content,
                                                List<String> images) {
        PostAggregate post = posts.get(postId);
        InteractionService.AddedComment added = interactions.comment(postId, user, parentId, content, images);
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
