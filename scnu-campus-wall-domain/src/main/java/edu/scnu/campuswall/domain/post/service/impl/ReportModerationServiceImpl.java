package edu.scnu.campuswall.domain.post.service.impl;

import edu.scnu.campuswall.domain.admin.service.IAdminAccountService;
import edu.scnu.campuswall.domain.post.adapter.repository.IReportModerationRepository;
import edu.scnu.campuswall.domain.post.model.entity.ReportEntity;
import edu.scnu.campuswall.domain.post.service.IReportModerationService;
import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.types.paging.Pagination;
import org.springframework.stereotype.Service;
import java.util.Set;

@Service
public class ReportModerationServiceImpl implements IReportModerationService {
    private final IAdminAccountService admins;
    private final IReportModerationRepository reports;
    public ReportModerationServiceImpl(IAdminAccountService admins, IReportModerationRepository reports) {
        this.admins = admins;
        this.reports = reports;
    }
    @Override
    public PageVO<ReportEntity> listReports(String admin, String status, int size, PagePositionVO cursor) {
        admins.requireAdmin(admin);
        Pagination.offset(1, size);
        if (status != null && !Set.of("pending", "accepted", "rejected").contains(status)) {
            throw BusinessException.invalid("举报状态无效");
        }
        return reports.listReports(status, size, cursor);
    }
    @Override
    public void process(String admin, String id, String status, String reason) {
        admins.requireAdmin(admin);
        if (status == null || !Set.of("accepted", "rejected").contains(status)) throw BusinessException.invalid("请选择成立或驳回");
        String text = reason == null ? "" : reason.strip();
        if (text.isEmpty() || text.length() > 200) throw BusinessException.invalid("处理原因应为 1 至 200 字");
        if (!reports.process(id, admin, status, text)) throw BusinessException.invalid("举报不存在或已经处理");
    }
    @Override
    public edu.scnu.campuswall.types.paging.NumberedPageVO<ReportEntity> listReportsPage(String admin, String status, int size, int page) {
        admins.requireAdmin(admin);
        Pagination.offset(page, size);
        if (status != null && !Set.of("pending", "accepted", "rejected").contains(status)) {
            throw BusinessException.invalid("举报状态无效");
        }
        return reports.listReportsPage(status, size, page);
    }
}
