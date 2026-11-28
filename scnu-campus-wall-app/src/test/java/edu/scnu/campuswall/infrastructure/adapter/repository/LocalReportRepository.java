package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IReportRepository;
import edu.scnu.campuswall.domain.post.model.entity.ReportCommandEntity;
import java.util.HashMap;
import java.util.Map;

public class LocalReportRepository implements IReportRepository {
    private final Map<String, Map<String, ReportCommandEntity>> reports = new HashMap<>();

    @Override
    public synchronized boolean insert(ReportCommandEntity command) {
        return reports.computeIfAbsent(command.postId(), (String postId) -> new HashMap<String, ReportCommandEntity>())
                .putIfAbsent(command.userId(), command) == null;
    }
}
