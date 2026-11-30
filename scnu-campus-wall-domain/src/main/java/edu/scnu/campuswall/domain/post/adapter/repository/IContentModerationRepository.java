package edu.scnu.campuswall.domain.post.adapter.repository;

import edu.scnu.campuswall.domain.post.model.entity.ModerationContentEntity;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;

public interface IContentModerationRepository {
    PageVO<ModerationContentEntity> listPosts(String keyword, int size, PagePositionVO cursor);
    PageVO<ModerationContentEntity> listComments(String keyword, String postId, int size, PagePositionVO cursor);
    boolean removePost(String postId);
}
