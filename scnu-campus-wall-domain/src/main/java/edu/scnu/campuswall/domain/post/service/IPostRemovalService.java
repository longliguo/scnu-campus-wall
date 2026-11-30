package edu.scnu.campuswall.domain.post.service;

import java.util.List;

public interface IPostRemovalService {
    void removePostContent(String postId);
    List<String> removeAuthorContent(String user, String cursor);
    void removeComment(String postId, String commentId, String user);
    void removeCategory(String code);
    List<String> activeCategories();
}
