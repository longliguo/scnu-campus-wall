package edu.scnu.campuswall.domain.post.service;

import edu.scnu.campuswall.domain.community.model.CommunityException;
import edu.scnu.campuswall.domain.post.adapter.repository.IMediaRepository;
import edu.scnu.campuswall.domain.post.model.entity.MediaEntity;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.UUID;

@Service
@Profile({"local", "test-memory"})
public class MediaService {
    public static final String PATH = "/api/v1/media/";
    private final IMediaRepository media;

    public MediaService(IMediaRepository media) {
        this.media = media;
    }

    public String upload(String owner, byte[] bytes) {
        if (bytes.length == 0 || bytes.length > 5 * 1024 * 1024) {
            throw CommunityException.invalid("请选择小于或等于 5 MB 的图片");
        }
        String type = imageType(bytes);
        String id = UUID.randomUUID().toString();
        media.save(new MediaEntity(id, owner, type, bytes));
        return PATH + id;
    }

    public MediaEntity get(String id) {
        return media.find(id).orElseThrow(() -> CommunityException.missing("图片不存在"));
    }

    public void requireOwner(String url, String user) {
        if (url == null || !url.startsWith(PATH)) throw CommunityException.invalid("图片必须先上传");
        var owner = media.findOwner(url.substring(PATH.length()))
                .orElseThrow(() -> CommunityException.missing("图片不存在"));
        if (!owner.equals(user)) {
            throw new CommunityException(CommunityException.Kind.FORBIDDEN, "请使用自己上传的图片");
        }
    }

    private static String imageType(byte[] bytes) {
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (readers.hasNext()) {
                var reader = readers.next();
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
