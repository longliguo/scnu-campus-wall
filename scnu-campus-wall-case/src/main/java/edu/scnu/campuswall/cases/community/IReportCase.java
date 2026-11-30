package edu.scnu.campuswall.cases.community;

import java.util.List;

public interface IReportCase {
    boolean report(String postId, String user, String type, String reason, List<String> images);
}
