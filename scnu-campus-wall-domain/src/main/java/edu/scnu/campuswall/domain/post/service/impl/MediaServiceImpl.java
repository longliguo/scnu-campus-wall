package edu.scnu.campuswall.domain.post.service.impl;

import edu.scnu.campuswall.domain.post.service.IMediaService;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.domain.post.adapter.port.IMediaStoragePort;
import edu.scnu.campuswall.domain.post.adapter.repository.IMediaRepository;
import edu.scnu.campuswall.domain.post.model.entity.MediaEntity;
import org.springframework.stereotype.Service;

import edu.scnu.campuswall.domain.post.model.entity.MediaUploadCommandEntity;
import java.util.UUID;

@Service
public class MediaServiceImpl implements IMediaService {
    private final IMediaRepository media;
    private final IMediaStoragePort storage;

    public MediaServiceImpl(IMediaRepository media, IMediaStoragePort storage) {
        this.media = media;
        this.storage = storage;
    }

    @Override
    public String upload(String owner, MediaUploadCommandEntity command) {
        command.validate();
        byte[] bytes = command.bytes();
        String type = command.contentType();
        String id = UUID.randomUUID().toString();
        IMediaRepository.MediaReference reference = media.stage(id, owner, type, bytes.length);
        try {
            storage.put(reference.bucket(), reference.key(), type, bytes);
            media.markReady(reference.recordId());
        } catch (RuntimeException error) {
            try {
                media.markFailed(reference.recordId());
            } catch (RuntimeException updateError) {
                error.addSuppressed(updateError);
            }
            throw error;
        }
        return id;
    }

    @Override
    public MediaEntity get(String id) {
        IMediaRepository.MediaReference reference =
                media.find(id).orElseThrow(() -> BusinessException.missing("图片不存在"));
        return new MediaEntity(id, reference.owner(), reference.type(), storage.get(reference.bucket(), reference.key()));
    }

    @Override
    public void requireOwner(String id, String user) {
        String owner = media.findOwner(id)
                .orElseThrow(() -> BusinessException.missing("图片不存在"));
        if (!owner.equals(user)) {
            throw new BusinessException(BusinessException.Kind.FORBIDDEN, "请使用自己上传的图片");
        }
    }
}
