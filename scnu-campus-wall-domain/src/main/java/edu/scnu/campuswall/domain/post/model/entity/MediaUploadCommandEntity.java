package edu.scnu.campuswall.domain.post.model.entity;

import edu.scnu.campuswall.types.exception.BusinessException;
import java.util.Set;

/** 已探测的上传输入；图片解码由入站适配器完成，限制由领域判断。 */
public record MediaUploadCommandEntity(byte[] bytes, String contentType, int width, int height) {
    private static final int MAX_SIZE_BYTES = 5 * 1024 * 1024;
    private static final long MAX_PIXELS = 24_000_000L;

    public static void requireSize(int size) {
        if (size == 0 || size > MAX_SIZE_BYTES) {
            throw BusinessException.invalid("请选择小于或等于 5 MB 的图片");
        }
    }

    public void validate() {
        requireSize(bytes.length);
        if (!Set.of("image/png", "image/jpeg", "image/gif").contains(contentType)) {
            throw BusinessException.invalid("请选择 PNG、JPEG 或 GIF 图片");
        }
        if (width < 1 || height < 1 || (long) width * height > MAX_PIXELS) {
            throw BusinessException.invalid("图片尺寸过大");
        }
    }
}
