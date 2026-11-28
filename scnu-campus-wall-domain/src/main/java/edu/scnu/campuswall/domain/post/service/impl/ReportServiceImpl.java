package edu.scnu.campuswall.domain.post.service.impl;

import edu.scnu.campuswall.domain.post.adapter.repository.IReportRepository;
import edu.scnu.campuswall.domain.post.model.entity.ReportCommandEntity;
import edu.scnu.campuswall.domain.post.service.IMediaService;
import edu.scnu.campuswall.domain.post.service.IReportService;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class ReportServiceImpl implements IReportService {
    private final IReportRepository reports;
    private final IMediaService media;

    public ReportServiceImpl(IReportRepository reports, IMediaService media) {
        this.reports = reports;
        this.media = media;
    }

    @Override
    public boolean report(String postId, String user, String type, String reason, List<String> images) {
        ReportCommandEntity command = new ReportCommandEntity(postId, user, type, reason, images);
        for (String image : command.images()) {
            media.requireOwner(image, user);
        }
        return reports.insert(command);
    }
}
