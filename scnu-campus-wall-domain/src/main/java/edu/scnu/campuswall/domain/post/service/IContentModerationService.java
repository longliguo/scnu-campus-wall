package edu.scnu.campuswall.domain.post.service;

import edu.scnu.campuswall.domain.post.model.entity.ModerationContentEntity;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;

public interface IContentModerationService {
    PageVO<ModerationContentEntity> listPosts(String admin, String keyword, int size, PagePositionVO cursor);
    PageVO<ModerationContentEntity> listComments(String admin, String keyword, String postId, int size, PagePositionVO cursor);
    void removePost(String admin, String postId);
    void removeComment(String admin, String postId, String commentId);
    edu.scnu.campuswall.types.paging.NumberedPageVO<ModerationContentEntity> listPostsPage(String admin, String keyword, int size, int page);
    edu.scnu.campuswall.types.paging.NumberedPageVO<ModerationContentEntity> listCommentsPage(String admin, String keyword, String postId, int size, int page);
}
