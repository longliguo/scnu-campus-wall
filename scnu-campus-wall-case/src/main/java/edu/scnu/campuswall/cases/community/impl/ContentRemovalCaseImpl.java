package edu.scnu.campuswall.cases.community.impl;

import edu.scnu.campuswall.cases.community.IContentRemovalCase;
import edu.scnu.campuswall.domain.profile.service.IProfileRemovalService;
import edu.scnu.campuswall.domain.post.service.IPostRemovalService;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.domain.notification.service.INotificationRemovalService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
public class ContentRemovalCaseImpl implements IContentRemovalCase {
    private final IProfileRemovalService profiles;
    private final IPostRemovalService content;
    private final IPostService posts;
    private final INotificationRemovalService notifications;

    public ContentRemovalCaseImpl(IProfileRemovalService profiles, IPostRemovalService content,
                                  IPostService posts, INotificationRemovalService notifications) {
        this.profiles = profiles;
        this.content = content;
        this.posts = posts;
        this.notifications = notifications;
    }

    @Override
    public void removeCategory(String code) { content.removeCategory(code); }

    @Override
    public void removeUser(String user) {
        profiles.lockUser(user);
        String cursor = "";
        List<String> ids;
        do {
            ids = content.removeAuthorContent(user, cursor);
            for (String id : ids) notifications.removeDeletedContent(id);
            if (!ids.isEmpty()) cursor = ids.get(ids.size() - 1);
        } while (ids.size() == 200);
        notifications.removeUser(user);
        profiles.removeUser(user);
    }

    @Override
    public void removePost(String postId, String user) {
        profiles.lockUser(user);
        posts.remove(postId, user);
        content.removePostContent(postId);
        notifications.removeDeletedContent(postId);
    }

    @Override
    public void removeComment(String postId, String commentId, String user) {
        profiles.lockUser(user);
        posts.lock(postId);
        content.removeComment(postId, commentId, user);
        notifications.removeDeletedContent(postId);
    }
}
