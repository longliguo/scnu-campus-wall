package edu.scnu.campuswall.domain.post.service;

import edu.scnu.campuswall.domain.post.model.entity.MediaEntity;
import edu.scnu.campuswall.domain.post.model.entity.MediaUploadCommandEntity;

/** Media 领域能力契约。 */
public interface IMediaService {
    String upload(String owner, MediaUploadCommandEntity command);
    MediaEntity get(String id);
    void requireOwner(String id, String user);
}
