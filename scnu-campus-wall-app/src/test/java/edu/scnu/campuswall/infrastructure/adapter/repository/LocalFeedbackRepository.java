package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IFeedbackRepository;
import edu.scnu.campuswall.domain.post.adapter.repository.IFeedbackModerationRepository;
import edu.scnu.campuswall.domain.post.model.entity.FeedbackEntity;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import java.time.Instant;
import java.util.Comparator;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

public class LocalFeedbackRepository implements IFeedbackRepository, IFeedbackModerationRepository {
    private final List<FeedbackEntity> feedback = new ArrayList<>();

    @Override
    public synchronized void insertFeedback(String user, String content) {
        Instant now = Instant.now();
        feedback.add(new FeedbackEntity(UUID.randomUUID().toString(), user, content, "pending", null, now, null, now));
    }

    @Override
    public synchronized PageVO<FeedbackEntity> listFeedback(String status, int size, PagePositionVO cursor) {
        List<FeedbackEntity> rows = feedback.stream()
                .filter((FeedbackEntity item) -> status == null || status.equals(item.status()))
                .filter((FeedbackEntity item) -> cursor == null || position(item).compareTo(cursor) < 0)
                .sorted(Comparator.comparing(FeedbackEntity::createdAt).thenComparing(FeedbackEntity::id).reversed())
                .limit(size + 1L).toList();
        List<FeedbackEntity> selected = rows.stream().limit(size).toList();
        boolean more = rows.size() > size;
        return new PageVO<>(selected, more, more ? position(selected.get(selected.size() - 1)) : null);
    }

    private PagePositionVO position(FeedbackEntity item) {
        return new PagePositionVO(0, 0, item.createdAt(), item.id());
    }

    @Override
    public synchronized boolean processFeedback(String id, String admin, String remark) {
        for (int index = 0; index < feedback.size(); index++) {
            FeedbackEntity item = feedback.get(index);
            if (item.id().equals(id) && item.status().equals("pending")) {
                feedback.set(index, new FeedbackEntity(id, item.userId(), item.content(), "processed", admin, Instant.now(), remark, item.createdAt()));
                return true;
            }
        }
        return false;
    }
    @Override
    public synchronized edu.scnu.campuswall.types.paging.NumberedPageVO<FeedbackEntity> listFeedbackPage(String status, int size, int page) {
        return edu.scnu.campuswall.test.support.MemoryPagination.numbered(feedback.stream()
                .filter((FeedbackEntity item) -> status == null || status.equals(item.status())),
                page, size, (FeedbackEntity item) -> position(item));
    }
}
