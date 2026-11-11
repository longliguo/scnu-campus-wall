package edu.scnu.campuswall.cases.community;

import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;

import java.util.List;

public interface IInteractionCase {
    InteractionVO like(long postId, String user, boolean active);
    InteractionVO favorite(long postId, String user, boolean active);
    CommentReactionVO likeComment(long postId, long commentId, String user, boolean active);
    CommentEntity comment(long postId, String user, Long parentId, String content, List<String> images);
    void removePost(long postId, String user);
}
