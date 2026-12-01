package edu.scnu.campuswall.domain.post.service;

import edu.scnu.campuswall.domain.post.model.entity.ReportEntity;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;

public interface IReportModerationService {
    PageVO<ReportEntity> listReports(String admin, String status, int size, PagePositionVO cursor);
    void process(String admin, String id, String status, String reason);
    edu.scnu.campuswall.types.paging.NumberedPageVO<ReportEntity> listReportsPage(String admin, String status, int size, int page);
}
