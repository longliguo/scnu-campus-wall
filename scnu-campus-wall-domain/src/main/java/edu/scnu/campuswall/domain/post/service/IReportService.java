package edu.scnu.campuswall.domain.post.service;

import java.util.List;

public interface IReportService {
    boolean report(String postId, String user, String type, String reason, List<String> images);
}
