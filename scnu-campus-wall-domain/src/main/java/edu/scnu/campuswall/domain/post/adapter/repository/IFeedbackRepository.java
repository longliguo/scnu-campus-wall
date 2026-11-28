package edu.scnu.campuswall.domain.post.adapter.repository;

/** 用户反馈的本地持久化。 */
public interface IFeedbackRepository {
    void insertFeedback(String user, String content);
}
