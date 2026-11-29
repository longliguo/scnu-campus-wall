package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IReportRepository;
import edu.scnu.campuswall.domain.post.model.entity.ReportCommandEntity;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import edu.scnu.campuswall.infrastructure.dao.IReportDao;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Repository
public class MysqlReportRepository implements IReportRepository {
    private final IProfileDao userIds;
    private final IMediaDao mediaIds;
    private final IReportDao reports;

    public MysqlReportRepository(IProfileDao userIds, IMediaDao mediaIds, IReportDao reports) {
        this.userIds = userIds;
        this.mediaIds = mediaIds;
        this.reports = reports;
    }

    @Override
    @Transactional
    public boolean insert(ReportCommandEntity command) {
        String id = UUID.randomUUID().toString();
        try {
            reports.insertReport(id, command.postId(), java.util.Objects.requireNonNull(userIds.getUserIdByCode(command.userId())), command.type(), command.reason());
        } catch (DuplicateKeyException error) {
            return false;
        }
        for (int index = 0; index < command.images().size(); index++) {
            reports.insertReportMedia(id, index + 1, java.util.Objects.requireNonNull(mediaIds.getReadyMediaIdByCode(command.images().get(index))));
        }
        return true;
    }
}
