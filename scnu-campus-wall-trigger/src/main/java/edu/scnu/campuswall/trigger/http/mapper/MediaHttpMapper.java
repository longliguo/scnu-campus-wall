package edu.scnu.campuswall.trigger.http.mapper;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.domain.post.model.entity.MediaUploadCommandEntity;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/** HTTP 媒体地址与领域标识的转换，以及上传内容的解码。 */
public final class MediaHttpMapper {
    private static final String PATH = "/api/v1/media/";
    private MediaHttpMapper() {}

    public static String id(String url) {
        if (url == null || url.isEmpty()) return url;
        if (!url.matches("/api/v1/media/[0-9a-f-]{36}")) {
            throw BusinessException.invalid("图片必须先上传");
        }
        return url.substring(PATH.length());
    }

    public static String url(String id) {
        return id == null || id.isEmpty() ? "" : PATH + id;
    }

    public static List<String> ids(List<String> urls) {
        if (urls == null) return List.of();
        return urls.stream().map((String value) -> {
            if (value == null || value.isEmpty()) throw BusinessException.invalid("图片必须先上传");
            return id(value);
        }).toList();
    }

    public static List<String> urls(List<String> ids) {
        return ids.stream().map(MediaHttpMapper::url).toList();
    }

    public static MediaUploadCommandEntity upload(byte[] bytes) {
        MediaUploadCommandEntity.requireSize(bytes.length);
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (readers.hasNext()) {
                ImageReader reader = readers.next();
                try {
                    reader.setInput(input, true, true);
                    MediaUploadCommandEntity command = new MediaUploadCommandEntity(bytes,
                            "image/" + reader.getFormatName().toLowerCase(Locale.ROOT),
                            reader.getWidth(0), reader.getHeight(0));
                    command.validate();
                    reader.read(0);
                    return command;
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException error) {
            throw BusinessException.invalid("无法识别图片");
        }
        throw BusinessException.invalid("请选择 PNG、JPEG 或 GIF 图片");
    }
}
