package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IFeedbackRepository;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IFeedbackDao;
import org.springframework.stereotype.Repository;

@Repository
public class MysqlFeedbackRepository implements IFeedbackRepository {
    private final IProfileDao userIds;
    private final IFeedbackDao feedback;

    public MysqlFeedbackRepository(IProfileDao userIds, IFeedbackDao feedback) {
        this.userIds = userIds;
        this.feedback = feedback;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public void insertFeedback(String user, String content) {
        feedback.insertFeedback(java.util.Objects.requireNonNull(userIds.getUserIdByCode(user)), content);
    }
}
