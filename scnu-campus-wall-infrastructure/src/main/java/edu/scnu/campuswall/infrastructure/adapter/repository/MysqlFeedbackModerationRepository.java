package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IFeedbackModerationRepository;
import edu.scnu.campuswall.domain.post.model.entity.FeedbackEntity;
import edu.scnu.campuswall.infrastructure.dao.IFeedbackDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.po.FeedbackPO;
import edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

@Repository
public class MysqlFeedbackModerationRepository implements IFeedbackModerationRepository {
    private final IFeedbackDao feedback;
    private final IProfileDao users;
    public MysqlFeedbackModerationRepository(IFeedbackDao feedback, IProfileDao users) {
        this.feedback = feedback;
        this.users = users;
    }

    @Override
    public PageVO<FeedbackEntity> listFeedback(String status, int size, PagePositionVO cursor) {
        List<FeedbackPO> rows = feedback.listFeedbackForModeration(status, size + 1, cursor);
        List<FeedbackPO> selected = rows.stream().limit(size).toList();
        if (selected.isEmpty()) return new PageVO<>(List.of(), false);
        Map<String, String> codes = new HashMap<>();
        for (CampusUserPO user : users.listUsersByIds(selected.stream().map(FeedbackPO::getUserId).distinct().toList())) {
            codes.put(user.getId(), user.getUserCode());
        }
        List<FeedbackEntity> items = selected.stream().map((FeedbackPO row) ->
                new FeedbackEntity(row.getId(), codes.get(row.getUserId()), row.getContent(), row.getStatus(),
                        row.getProcessedBy(), row.getUpdateTime(), row.getProcessingRemark(), row.getCreateTime())).toList();
        boolean more = rows.size() > size;
        FeedbackEntity last = items.get(items.size() - 1);
        return new PageVO<>(items, more, more ? new PagePositionVO(0, 0, last.createdAt(), last.id()) : null);
    }

    @Override
    public boolean processFeedback(String id, String admin, String remark) {
        return feedback.updateFeedbackProcessed(id, admin, remark) == 1;
    }
    @Override
    public edu.scnu.campuswall.types.paging.NumberedPageVO<FeedbackEntity> listFeedbackPage(String status, int size, int page) {
        long total = feedback.countFeedbackForModeration(status);
        if (total == 0) return new edu.scnu.campuswall.types.paging.NumberedPageVO<>(List.of(), 0);
        List<FeedbackPO> rows = feedback.listFeedbackForModerationPage(status, size, edu.scnu.campuswall.types.paging.Pagination.offset(page, size));
        List<FeedbackPO> selected = rows.stream().limit(size).toList();
        if (selected.isEmpty()) return new edu.scnu.campuswall.types.paging.NumberedPageVO<>(List.of(), total);
        Map<String, String> codes = new HashMap<>();
        for (CampusUserPO user : users.listUsersByIds(selected.stream().map(FeedbackPO::getUserId).distinct().toList())) {
            codes.put(user.getId(), user.getUserCode());
        }
        List<FeedbackEntity> items = selected.stream().map((FeedbackPO row) ->
                new FeedbackEntity(row.getId(), codes.get(row.getUserId()), row.getContent(), row.getStatus(),
                        row.getProcessedBy(), row.getUpdateTime(), row.getProcessingRemark(), row.getCreateTime())).toList();
        return new edu.scnu.campuswall.types.paging.NumberedPageVO<>(items, total);
    }
}
