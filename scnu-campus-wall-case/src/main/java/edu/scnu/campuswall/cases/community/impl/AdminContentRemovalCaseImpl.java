package edu.scnu.campuswall.cases.community.impl;

import edu.scnu.campuswall.cases.community.IAdminContentRemovalCase;
import edu.scnu.campuswall.domain.post.service.IContentModerationService;
import edu.scnu.campuswall.domain.post.service.IPostRemovalService;
import edu.scnu.campuswall.domain.notification.service.INotificationRemovalService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED, rollbackFor = Exception.class)
public class AdminContentRemovalCaseImpl implements IAdminContentRemovalCase {
    private final IContentModerationService moderation;
    private final IPostRemovalService removal;
    private final INotificationRemovalService notifications;
    public AdminContentRemovalCaseImpl(IContentModerationService moderation, IPostRemovalService removal,
            INotificationRemovalService notifications) {
        this.moderation = moderation;
        this.removal = removal;
        this.notifications = notifications;
    }
    @Override
    public void removePost(String admin, String postId) {
        moderation.removePost(admin, postId);
        removal.removePostContent(postId);
        notifications.removeDeletedContent(postId);
    }
    @Override
    public void removeComment(String admin, String postId, String commentId) {
        moderation.removeComment(admin, postId, commentId);
        notifications.removeDeletedContent(postId);
    }
}
