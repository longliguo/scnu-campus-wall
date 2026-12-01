package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IReportRepository;
import edu.scnu.campuswall.domain.post.model.entity.ReportCommandEntity;
import java.util.HashMap;
import java.util.Map;

public class LocalReportRepository implements IReportRepository, edu.scnu.campuswall.domain.post.adapter.repository.IReportModerationRepository {
    private final Map<String, Map<String, ReportCommandEntity>> reports = new HashMap<>();
    private final Map<String, edu.scnu.campuswall.domain.post.model.entity.ReportEntity> moderation = new HashMap<>();

    @Override
    public synchronized boolean insert(ReportCommandEntity command) {
        boolean inserted = reports.computeIfAbsent(command.postId(), (String postId) -> new HashMap<String, ReportCommandEntity>())
                .putIfAbsent(command.userId(), command) == null;
        if (inserted) {
            String id = java.util.UUID.randomUUID().toString();
            moderation.put(id, new edu.scnu.campuswall.domain.post.model.entity.ReportEntity(id, command.postId(), command.userId(),
                    command.type(), command.reason(), command.images(), "pending", null, null, null, java.time.Instant.now()));
        }
        return inserted;
    }
    @Override
    public synchronized edu.scnu.campuswall.types.paging.PageVO<edu.scnu.campuswall.domain.post.model.entity.ReportEntity> listReports(
            String status, int size, edu.scnu.campuswall.types.paging.PagePositionVO cursor) {
        return edu.scnu.campuswall.test.support.MemoryPagination.seek(moderation.values().stream()
                .filter((edu.scnu.campuswall.domain.post.model.entity.ReportEntity row) -> status == null || status.equals(row.status())),
                cursor, 1, size, (edu.scnu.campuswall.domain.post.model.entity.ReportEntity row) ->
                        new edu.scnu.campuswall.types.paging.PagePositionVO(0, 0, row.createdAt(), row.id()));
    }
    @Override
    public synchronized boolean process(String id, String admin, String status, String reason) {
        edu.scnu.campuswall.domain.post.model.entity.ReportEntity row = moderation.get(id);
        if (row == null || !row.status().equals("pending")) return false;
        moderation.put(id, new edu.scnu.campuswall.domain.post.model.entity.ReportEntity(row.id(), row.postId(), row.reporterId(),
                row.type(), row.reason(), row.images(), status, admin, java.time.Instant.now(), reason, row.createdAt()));
        return true;
    }
    @Override
    public synchronized edu.scnu.campuswall.types.paging.NumberedPageVO<edu.scnu.campuswall.domain.post.model.entity.ReportEntity> listReportsPage(
            String status, int size, int page) {
        return edu.scnu.campuswall.test.support.MemoryPagination.numbered(moderation.values().stream()
                .filter((edu.scnu.campuswall.domain.post.model.entity.ReportEntity row) -> status == null || status.equals(row.status())),
                page, size, (edu.scnu.campuswall.domain.post.model.entity.ReportEntity row) ->
                        new edu.scnu.campuswall.types.paging.PagePositionVO(0, 0, row.createdAt(), row.id()));
    }
}
