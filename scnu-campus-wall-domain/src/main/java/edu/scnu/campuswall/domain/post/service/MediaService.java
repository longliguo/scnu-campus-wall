package edu.scnu.campuswall.domain.post.service;

import edu.scnu.campuswall.domain.community.model.CommunityException;
import edu.scnu.campuswall.domain.post.adapter.port.IMediaStoragePort;
import edu.scnu.campuswall.domain.post.adapter.repository.IMediaRepository;
import edu.scnu.campuswall.domain.post.model.entity.MediaEntity;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.UUID;
import java.util.Iterator;

@Service
@Profile({"local", "test-memory"})
public class MediaService {
    public static final String PATH = "/api/v1/media/";
    private final IMediaRepository media;
    private final IMediaStoragePort storage;

    public MediaService(IMediaRepository media, IMediaStoragePort storage) {
        this.media = media;
        this.storage = storage;
    }

    public String upload(String owner, byte[] bytes) {
        if (bytes.length == 0 || bytes.length > 5 * 1024 * 1024) {
            throw CommunityException.invalid("请选择小于或等于 5 MB 的图片");
        }
        String type = imageType(bytes);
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
        return PATH + id;
    }

    public MediaEntity get(String id) {
        IMediaRepository.MediaReference reference =
                media.find(id).orElseThrow(() -> CommunityException.missing("图片不存在"));
        return new MediaEntity(id, reference.owner(), reference.type(), storage.get(reference.bucket(), reference.key()));
    }

    public void requireOwner(String url, String user) {
        if (url == null || !url.startsWith(PATH)) throw CommunityException.invalid("图片必须先上传");
        String owner = media.findOwner(url.substring(PATH.length()))
                .orElseThrow(() -> CommunityException.missing("图片不存在"));
        if (!owner.equals(user)) {
            throw new CommunityException(CommunityException.Kind.FORBIDDEN, "请使用自己上传的图片");
        }
    }

    private static String imageType(byte[] bytes) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (readers.hasNext()) {
                ImageReader reader = readers.next();
                try {
                    reader.setInput(input, true, true);
                    if ((long) reader.getWidth(0) * reader.getHeight(0) > 24_000_000) {
                        throw CommunityException.invalid("图片尺寸过大");
                    }
                    String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                    if ("png".equals(format) || "jpeg".equals(format) || "gif".equals(format)) {
                        return "image/" + format;
                    }
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException e) {
            throw CommunityException.invalid("无法识别图片");
        }
        throw CommunityException.invalid("请选择 PNG、JPEG 或 GIF 图片");
    }
}
