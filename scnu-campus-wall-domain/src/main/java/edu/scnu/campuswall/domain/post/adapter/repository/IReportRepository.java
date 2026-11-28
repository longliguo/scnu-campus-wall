package edu.scnu.campuswall.domain.post.adapter.repository;

import edu.scnu.campuswall.domain.post.model.entity.ReportCommandEntity;

/** 举报及证据的本地持久化。 */
public interface IReportRepository {
    boolean insert(ReportCommandEntity command);
}
