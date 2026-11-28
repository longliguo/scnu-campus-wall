package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IFeedbackRepository;
import edu.scnu.campuswall.infrastructure.dao.CampusIds;
import edu.scnu.campuswall.infrastructure.dao.IFeedbackDao;
import org.springframework.stereotype.Repository;

@Repository
public class MysqlFeedbackRepository implements IFeedbackRepository {
    private final CampusIds db;
    private final IFeedbackDao feedback;

    public MysqlFeedbackRepository(CampusIds db, IFeedbackDao feedback) {
        this.db = db;
        this.feedback = feedback;
    }

    @Override
    public void insertFeedback(String user, String content) {
        feedback.insertFeedback(db.userId(user), content);
    }
}
