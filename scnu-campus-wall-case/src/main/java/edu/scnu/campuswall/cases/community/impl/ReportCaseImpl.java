package edu.scnu.campuswall.cases.community.impl;

import edu.scnu.campuswall.cases.community.IReportCase;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.domain.post.service.IReportService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class ReportCaseImpl implements IReportCase {
    private final edu.scnu.campuswall.domain.profile.service.IProfileRemovalService profiles;
    private final IPostService posts;
    private final IReportService reports;
    public ReportCaseImpl(IPostService posts, IReportService reports, edu.scnu.campuswall.domain.profile.service.IProfileRemovalService profiles) {
        this.profiles = profiles;
        this.posts = posts;
        this.reports = reports;
    }
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public boolean report(String postId, String user, String type, String reason, List<String> images) {
        profiles.lockUsers(List.of(user, posts.get(postId).authorId()));
        posts.lock(postId);
        return reports.report(postId, user, type, reason, images);
    }
}
