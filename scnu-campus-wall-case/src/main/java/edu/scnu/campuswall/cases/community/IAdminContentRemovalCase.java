package edu.scnu.campuswall.cases.community;

public interface IAdminContentRemovalCase {
    void removePost(String admin, String postId);
    void removeComment(String admin, String postId, String commentId);
}
