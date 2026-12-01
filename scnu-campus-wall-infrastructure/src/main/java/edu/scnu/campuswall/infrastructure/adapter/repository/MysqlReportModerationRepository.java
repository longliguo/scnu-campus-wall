package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IReportModerationRepository;
import edu.scnu.campuswall.domain.post.model.entity.ReportEntity;
import edu.scnu.campuswall.infrastructure.dao.IReportDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import edu.scnu.campuswall.infrastructure.dao.po.ReportPO;
import edu.scnu.campuswall.infrastructure.dao.po.ReportMediaPO;
import edu.scnu.campuswall.infrastructure.dao.po.MediaPO;
import edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.ArrayList;

@Repository
public class MysqlReportModerationRepository implements IReportModerationRepository {
    private final IReportDao reports;
    private final IMediaDao media;
    private final IProfileDao users;
    public MysqlReportModerationRepository(IReportDao reports, IMediaDao media, IProfileDao users) {
        this.reports = reports;
        this.media = media;
        this.users = users;
    }
    @Override
    public PageVO<ReportEntity> listReports(String status, int size, PagePositionVO cursor) {
        List<ReportPO> rows = reports.listReportsForModeration(status, size + 1, cursor);
        List<ReportPO> selected = rows.stream().limit(size).toList();
        if (selected.isEmpty()) return new PageVO<>(List.of(), false);
        List<ReportMediaPO> relations = reports.listReportMediaByReportIds(selected.stream().map(ReportPO::getId).toList());
        Map<String, String> codes = new HashMap<>();
        if (!relations.isEmpty()) {
            for (MediaPO row : media.listMediaByIds(relations.stream().map(ReportMediaPO::getMediaId).distinct().toList())) {
                codes.put(row.getId(), row.getMediaCode());
            }
        }
        Map<String, List<String>> images = new HashMap<>();
        for (ReportMediaPO row : relations) {
            String code = codes.get(row.getMediaId());
            if (code != null) images.computeIfAbsent(row.getReportId(), (String ignored) -> new ArrayList<String>()).add(code);
        }
        Map<String, String> reporters = new HashMap<>();
        for (CampusUserPO user : users.listUsersByIds(selected.stream().map(ReportPO::getReporterId).distinct().toList())) {
            reporters.put(user.getId(), user.getUserCode());
        }
        List<ReportEntity> items = selected.stream().map((ReportPO row) -> new ReportEntity(row.getId(), row.getPostId(),
                reporters.get(row.getReporterId()), row.getReasonType(), row.getReason(), images.getOrDefault(row.getId(), List.of()),
                row.getStatus(), row.getProcessedBy(), row.getProcessedAt(), row.getProcessingReason(), row.getCreateTime())).toList();
        boolean more = rows.size() > size;
        ReportEntity last = items.get(items.size() - 1);
        return new PageVO<>(items, more, more ? new PagePositionVO(0, 0, last.createdAt(), last.id()) : null);
    }
    @Override
    public boolean process(String id, String admin, String status, String reason) {
        return reports.updateReportProcessed(id, admin, status, reason) == 1;
    }
    @Override
    public edu.scnu.campuswall.types.paging.NumberedPageVO<ReportEntity> listReportsPage(String status, int size, int page) {
        long total = reports.countReportsForModeration(status);
        if (total == 0) return new edu.scnu.campuswall.types.paging.NumberedPageVO<>(List.of(), 0);
        List<ReportPO> rows = reports.listReportsForModerationPage(status, size, edu.scnu.campuswall.types.paging.Pagination.offset(page, size));
        List<ReportPO> selected = rows.stream().limit(size).toList();
        if (selected.isEmpty()) return new edu.scnu.campuswall.types.paging.NumberedPageVO<>(List.of(), total);
        List<ReportMediaPO> relations = reports.listReportMediaByReportIds(selected.stream().map(ReportPO::getId).toList());
        Map<String, String> codes = new HashMap<>();
        if (!relations.isEmpty()) {
            for (MediaPO row : media.listMediaByIds(relations.stream().map(ReportMediaPO::getMediaId).distinct().toList())) {
                codes.put(row.getId(), row.getMediaCode());
            }
        }
        Map<String, List<String>> images = new HashMap<>();
        for (ReportMediaPO row : relations) {
            String code = codes.get(row.getMediaId());
            if (code != null) images.computeIfAbsent(row.getReportId(), (String ignored) -> new ArrayList<String>()).add(code);
        }
        Map<String, String> reporters = new HashMap<>();
        for (CampusUserPO user : users.listUsersByIds(selected.stream().map(ReportPO::getReporterId).distinct().toList())) {
            reporters.put(user.getId(), user.getUserCode());
        }
        List<ReportEntity> items = selected.stream().map((ReportPO row) -> new ReportEntity(row.getId(), row.getPostId(),
                reporters.get(row.getReporterId()), row.getReasonType(), row.getReason(), images.getOrDefault(row.getId(), List.of()),
                row.getStatus(), row.getProcessedBy(), row.getProcessedAt(), row.getProcessingReason(), row.getCreateTime())).toList();
        return new edu.scnu.campuswall.types.paging.NumberedPageVO<>(items, total);
    }
}
