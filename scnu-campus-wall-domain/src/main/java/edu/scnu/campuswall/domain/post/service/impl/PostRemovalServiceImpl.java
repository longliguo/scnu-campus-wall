package edu.scnu.campuswall.domain.post.service.impl;

import edu.scnu.campuswall.domain.post.adapter.repository.IPostRemovalRepository;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.service.IInteractionService;
import edu.scnu.campuswall.domain.post.service.IPostRemovalService;
import edu.scnu.campuswall.types.exception.BusinessException;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class PostRemovalServiceImpl implements IPostRemovalService {
    private final IPostRemovalRepository repository;
    private final IInteractionService interactions;

    public PostRemovalServiceImpl(IPostRemovalRepository repository, IInteractionService interactions) {
        this.repository = repository;
        this.interactions = interactions;
    }

    @Override
    public void removePostContent(String postId) { repository.removePostContent(postId); }

    @Override
    public List<String> removeAuthorContent(String user, String cursor) { return repository.removeAuthorContent(user, cursor); }

    @Override
    public void removeComment(String postId, String commentId, String user) {
        CommentEntity comment = interactions.requireComment(postId, commentId);
        if (!comment.authorId().equals(user)) {
            throw new BusinessException(BusinessException.Kind.FORBIDDEN, "只能删除自己的评论");
        }
        repository.removeCommentTree(postId, commentId);
    }

    @Override
    public void removeCategory(String code) {
        if (!repository.lockCategory(code)) throw BusinessException.missing("分类不存在");
        if (repository.countActivePosts(code) > 0) throw BusinessException.invalid("分类下仍有帖子，不能删除");
        repository.removeCategory(code);
    }

    @Override
    public List<String> activeCategories() { return repository.activeCategories(); }
}
