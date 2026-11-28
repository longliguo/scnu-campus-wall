package edu.scnu.campuswall.cases.community;

import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;

import java.util.List;

public interface IInteractionCase {
    InteractionVO like(String postId, String user, boolean active);

    InteractionVO favorite(String postId, String user, boolean active);

    CommentReactionVO likeComment(String postId, String commentId, String user, boolean active);

    CommentEntity comment(String postId, String user, String parentId, String content, List<String> images);

    void removePost(String postId, String user);
}
