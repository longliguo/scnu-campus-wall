package edu.scnu.campuswall.cases.community;

public interface IContentRemovalCase {
    void removeCategory(String code);
    void removeUser(String user);
    void removePost(String postId, String user);
    void removeComment(String postId, String commentId, String user);
}
