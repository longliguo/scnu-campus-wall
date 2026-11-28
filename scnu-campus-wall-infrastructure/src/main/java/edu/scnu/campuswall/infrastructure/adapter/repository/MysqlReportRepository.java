package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IReportRepository;
import edu.scnu.campuswall.domain.post.model.entity.ReportCommandEntity;
import edu.scnu.campuswall.infrastructure.dao.CampusIds;
import edu.scnu.campuswall.infrastructure.dao.IReportDao;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Repository
public class MysqlReportRepository implements IReportRepository {
    private final CampusIds db;
    private final IReportDao reports;

    public MysqlReportRepository(CampusIds db, IReportDao reports) {
        this.db = db;
        this.reports = reports;
    }

    @Override
    @Transactional
    public boolean insert(ReportCommandEntity command) {
        String id = UUID.randomUUID().toString();
        try {
            reports.insertReport(id, command.postId(), db.userId(command.userId()), command.type(), command.reason());
        } catch (DuplicateKeyException error) {
            return false;
        }
        for (int index = 0; index < command.images().size(); index++) {
            reports.insertReportMedia(id, index + 1, db.mediaId(command.images().get(index)));
        }
        return true;
    }
}
