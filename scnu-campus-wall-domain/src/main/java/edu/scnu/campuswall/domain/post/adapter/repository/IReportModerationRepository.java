package edu.scnu.campuswall.domain.post.adapter.repository;

import edu.scnu.campuswall.domain.post.model.entity.ReportEntity;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;

public interface IReportModerationRepository {
    PageVO<ReportEntity> listReports(String status, int size, PagePositionVO cursor);
    boolean process(String id, String admin, String status, String reason);
    edu.scnu.campuswall.types.paging.NumberedPageVO<ReportEntity> listReportsPage(String status, int size, int page);
}
