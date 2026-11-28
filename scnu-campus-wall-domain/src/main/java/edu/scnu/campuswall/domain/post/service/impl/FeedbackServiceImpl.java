package edu.scnu.campuswall.domain.post.service.impl;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.domain.post.adapter.repository.IFeedbackRepository;
import edu.scnu.campuswall.domain.post.service.IFeedbackService;
import org.springframework.stereotype.Service;

@Service
public class FeedbackServiceImpl implements IFeedbackService {
    private final IFeedbackRepository feedback;

    public FeedbackServiceImpl(IFeedbackRepository feedback) {
        this.feedback = feedback;
    }

    @Override
    public void feedback(String user, String content) {
        String text = content == null ? "" : content.strip();
        if (text.isEmpty() || text.length() > 1000) {
            throw BusinessException.invalid("反馈内容应为 1 至 1000 个字符");
        }
        feedback.insertFeedback(user, text);
    }
}
