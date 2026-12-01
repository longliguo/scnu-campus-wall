package edu.scnu.campuswall.domain.post.service.impl;

import edu.scnu.campuswall.domain.admin.service.IAdminAccountService;
import edu.scnu.campuswall.domain.post.adapter.repository.IFeedbackModerationRepository;
import edu.scnu.campuswall.domain.post.model.entity.FeedbackEntity;
import edu.scnu.campuswall.domain.post.service.IFeedbackModerationService;
import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.types.paging.Pagination;
import org.springframework.stereotype.Service;
import java.util.Set;

@Service
public class FeedbackModerationServiceImpl implements IFeedbackModerationService {
    private final IAdminAccountService admins;
    private final IFeedbackModerationRepository feedback;

    public FeedbackModerationServiceImpl(IAdminAccountService admins, IFeedbackModerationRepository feedback) {
        this.admins = admins;
        this.feedback = feedback;
    }

    @Override
    public PageVO<FeedbackEntity> list(String admin, String status, int size, PagePositionVO cursor) {
        admins.requireAdmin(admin);
        Pagination.offset(1, size);
        if (status != null && !Set.of("pending", "processed").contains(status)) throw BusinessException.invalid("反馈状态无效");
        return feedback.listFeedback(status, size, cursor);
    }

    @Override
    public void process(String admin, String id, String remark) {
        admins.requireAdmin(admin);
        String text = remark == null ? "" : remark.strip();
        if (text.isEmpty() || text.length() > 200) throw BusinessException.invalid("处理备注应为 1 至 200 字");
        if (!feedback.processFeedback(id, admin, text)) throw BusinessException.invalid("反馈不存在或已经处理");
    }
    @Override
    public edu.scnu.campuswall.types.paging.NumberedPageVO<FeedbackEntity> listPage(String admin, String status, int size, int page) {
        admins.requireAdmin(admin);
        Pagination.offset(page, size);
        if (status != null && !Set.of("pending", "processed").contains(status)) throw BusinessException.invalid("反馈状态无效");
        return feedback.listFeedbackPage(status, size, page);
    }
}
