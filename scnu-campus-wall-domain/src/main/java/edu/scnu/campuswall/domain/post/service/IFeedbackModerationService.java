package edu.scnu.campuswall.domain.post.service;

import edu.scnu.campuswall.domain.post.model.entity.FeedbackEntity;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;

public interface IFeedbackModerationService {
    PageVO<FeedbackEntity> list(String admin, String status, int size, PagePositionVO cursor);
    void process(String admin, String id, String remark);
    edu.scnu.campuswall.types.paging.NumberedPageVO<FeedbackEntity> listPage(String admin, String status, int size, int page);
}
