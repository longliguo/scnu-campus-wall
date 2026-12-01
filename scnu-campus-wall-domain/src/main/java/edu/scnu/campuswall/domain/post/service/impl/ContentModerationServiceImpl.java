package edu.scnu.campuswall.domain.post.service.impl;

import edu.scnu.campuswall.domain.admin.service.IAdminAccountService;
import edu.scnu.campuswall.domain.post.adapter.repository.IContentModerationRepository;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostRemovalRepository;
import edu.scnu.campuswall.domain.post.model.entity.ModerationContentEntity;
import edu.scnu.campuswall.domain.post.service.IContentModerationService;
import edu.scnu.campuswall.domain.post.service.IInteractionService;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.types.paging.Pagination;
import org.springframework.stereotype.Service;

@Service
public class ContentModerationServiceImpl implements IContentModerationService {
    private final IAdminAccountService admins;
    private final IContentModerationRepository content;
    private final IPostRemovalRepository removal;
    private final IPostService posts;
    private final IInteractionService interactions;
    public ContentModerationServiceImpl(IAdminAccountService admins, IContentModerationRepository content,
            IPostRemovalRepository removal, IPostService posts, IInteractionService interactions) {
        this.admins = admins;
        this.content = content;
        this.removal = removal;
        this.posts = posts;
        this.interactions = interactions;
    }
    @Override
    public PageVO<ModerationContentEntity> listPosts(String admin, String keyword, int size, PagePositionVO cursor) {
        validate(admin, keyword, size);
        return content.listPosts(keyword == null ? "" : keyword.strip(), size, cursor);
    }
    @Override
    public PageVO<ModerationContentEntity> listComments(String admin, String keyword, String postId, int size, PagePositionVO cursor) {
        validate(admin, keyword, size);
        return content.listComments(keyword == null ? "" : keyword.strip(), postId, size, cursor);
    }
    @Override
    public void removePost(String admin, String postId) {
        admins.requireAdmin(admin);
        if (!content.removePost(postId)) throw BusinessException.missing("帖子不存在或已删除");
    }
    @Override
    public void removeComment(String admin, String postId, String commentId) {
        admins.requireAdmin(admin);
        posts.lock(postId);
        interactions.requireComment(postId, commentId);
        removal.removeCommentTree(postId, commentId);
    }
    private void validate(String admin, String keyword, int size) {
        admins.requireAdmin(admin);
        Pagination.offset(1, size);
        if (keyword != null && keyword.length() > 100) throw BusinessException.invalid("搜索条件最多 100 字");
    }
    @Override
    public edu.scnu.campuswall.types.paging.NumberedPageVO<ModerationContentEntity> listPostsPage(String admin, String keyword, int size, int page) {
        validate(admin, keyword, size);
        Pagination.offset(page, size);
        return content.listPostsPage(keyword == null ? "" : keyword.strip(), size, page);
    }
    @Override
    public edu.scnu.campuswall.types.paging.NumberedPageVO<ModerationContentEntity> listCommentsPage(String admin, String keyword, String postId, int size, int page) {
        validate(admin, keyword, size);
        Pagination.offset(page, size);
        return content.listCommentsPage(keyword == null ? "" : keyword.strip(), postId, size, page);
    }
}
