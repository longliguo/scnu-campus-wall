package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IFeedbackRepository;
import java.util.ArrayList;
import java.util.List;

public class LocalFeedbackRepository implements IFeedbackRepository {
    private record Feedback(String user, String content) {}
    private final List<Feedback> feedback = new ArrayList<>();

    @Override
    public synchronized void insertFeedback(String user, String content) {
        feedback.add(new Feedback(user, content));
    }
}
