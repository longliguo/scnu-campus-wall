package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.post.adapter.repository.IMediaRepository.MediaReference;
import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlMediaRepository;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.po.MediaPO;
import edu.scnu.campuswall.infrastructure.minio.MinioObjectStorage;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MediaStoragePathTest {
    private static final String ID = "12345678-1234-1234-1234-123456789abc";

    @Test
    void stagesImageUnderShanghaiUploadDateAndPersistsItsLocation() {
        IProfileDao users = mock(IProfileDao.class);
        IMediaDao media = mock(IMediaDao.class);
        when(users.getUserIdByCode("owner")).thenReturn("owner-id");
        LocalDate before = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        MediaReference reference = new MysqlMediaRepository(users, media, "scnu-campus-wall")
                .stage(ID, "owner", "image/png", 3);
        LocalDate after = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        String prefix = "images/";
        assertTrue(reference.key().matches("images/\\d{4}/\\d{2}/\\d{2}/" + ID));
        LocalDate day = LocalDate.parse(reference.key().substring(prefix.length(), prefix.length() + 10),
                DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        assertTrue(day.equals(before) || day.equals(after));
        ArgumentCaptor<MediaPO> row = ArgumentCaptor.forClass(MediaPO.class);
        verify(media).insertMedia(row.capture());
        assertEquals("scnu-campus-wall", row.getValue().getBucketName());
        assertEquals(reference.key(), new String(row.getValue().getObjectKey(), StandardCharsets.UTF_8));
    }

    @Test
    void readsDatedKeysButRejectsLegacyAndTraversal() throws Exception {
        HttpClient http = mock(HttpClient.class);
        @SuppressWarnings("unchecked")
        HttpResponse<byte[]> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn(new byte[]{1});
        when(http.send(any(HttpRequest.class), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<byte[]>>any()))
                .thenReturn(response);
        MinioObjectStorage storage = new MinioObjectStorage(http, URI.create("http://localhost:9000"),
                "test", "test");
        String dated = "images/2026/11/30/" + ID;
        assertArrayEquals(new byte[]{1}, storage.get("scnu-campus-wall", dated));
        assertThrows(IllegalArgumentException.class, () -> storage.get("scnu-campus-wall", "images/" + ID));
        ArgumentCaptor<HttpRequest> request = ArgumentCaptor.forClass(HttpRequest.class);
        verify(http).send(request.capture(), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<byte[]>>any());
        assertEquals("/scnu-campus-wall/" + dated, request.getAllValues().get(0).uri().getPath());
        assertThrows(IllegalArgumentException.class,
                () -> storage.get("scnu-campus-wall", "images/2026/11/30/../" + ID));
    }
}
