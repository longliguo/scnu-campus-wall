package edu.scnu.campuswall.trigger.http.mapper;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.domain.post.model.entity.MediaUploadCommandEntity;
import org.junit.jupiter.api.Test;
import java.util.Base64;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class MediaHttpMapperTest {
    @Test
    void convertsHttpUrlsAndDomainIdentifiersInBothDirections() {
        String id = "11111111-1111-1111-1111-111111111111";
        assertEquals(id, MediaHttpMapper.id(MediaHttpMapper.url(id)));
        assertEquals(List.of(id), MediaHttpMapper.ids(List.of(MediaHttpMapper.url(id))));
        assertEquals(List.of(MediaHttpMapper.url(id)), MediaHttpMapper.urls(List.of(id)));
        assertNull(MediaHttpMapper.id(null));
        assertEquals("", MediaHttpMapper.url(""));
        assertThrows(BusinessException.class, () -> MediaHttpMapper.id("https://example.org/image.png"));
        assertThrows(BusinessException.class, () -> MediaHttpMapper.ids(java.util.Arrays.asList((String) null)));
        assertThrows(BusinessException.class, () -> MediaHttpMapper.ids(List.of("")));
    }

    @Test
    void inspectsActualImageBytesAndLeavesRestrictionsInDomain() {
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/X7sAAAAASUVORK5CYII=");
        MediaUploadCommandEntity image = MediaHttpMapper.upload(png);
        assertEquals("image/png", image.contentType());
        assertEquals(1, image.width());
        assertEquals(1, image.height());
        assertDoesNotThrow(image::validate);
        assertThrows(BusinessException.class, () -> MediaHttpMapper.upload(new byte[]{1, 2, 3}));
        assertThrows(BusinessException.class, () ->
                new MediaUploadCommandEntity(png, "image/bmp", 1, 1).validate());
        assertThrows(BusinessException.class, () ->
                new MediaUploadCommandEntity(png, "image/png", 6000, 4001).validate());
        assertDoesNotThrow(() -> new MediaUploadCommandEntity(png, "image/png", 6000, 4000).validate());
        assertThrows(BusinessException.class, () -> MediaUploadCommandEntity.requireSize(5 * 1024 * 1024 + 1));
    }
}
