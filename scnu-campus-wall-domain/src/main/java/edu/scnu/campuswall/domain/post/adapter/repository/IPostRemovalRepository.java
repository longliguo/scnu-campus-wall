package edu.scnu.campuswall.domain.post.adapter.repository;

import java.util.List;

/** 内容删除及历史记录保留；附件不参与删除。 */
public interface IPostRemovalRepository {
    void removePostContent(String postId);
    List<String> removeAuthorContent(String user, String cursor);
    void removeCommentTree(String postId, String commentId);
    boolean lockCategory(String code);
    long countActivePosts(String category);
    void removeCategory(String code);
    List<String> activeCategories();
}
