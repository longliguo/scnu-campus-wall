package edu.scnu.campuswall.domain.post.adapter.repository;

import edu.scnu.campuswall.domain.post.model.entity.FeedbackEntity;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;


public interface IFeedbackModerationRepository {
    PageVO<FeedbackEntity> listFeedback(String status, int size, PagePositionVO cursor);
    boolean processFeedback(String id, String admin, String remark);
    edu.scnu.campuswall.types.paging.NumberedPageVO<FeedbackEntity> listFeedbackPage(String status, int size, int page);
}
