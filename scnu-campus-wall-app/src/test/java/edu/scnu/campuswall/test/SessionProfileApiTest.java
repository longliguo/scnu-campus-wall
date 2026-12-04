package edu.scnu.campuswall.test;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;

import static org.junit.jupiter.api.Assertions.*;

class SessionProfileApiTest {
    @Test
    void isolatesProfilesAndSimulatesVerification() throws Exception {
        try (ApiClient api = new ApiClient(true)) {
            api.approvedCall("GET", "/me", "invalid", null, 401);
            String first = api.login("student-a");
            String second = api.login("student-b");
            assertNotEquals(first, second);
            JsonNode before = api.approvedCall("GET", "/me", second, null, 200);
            api.approvedCall("PATCH", "/me", first, "{\"nickname\":\"南海同学\"}", 200);
            assertEquals("南海同学", api.approvedCall("GET", "/me", first, null, 200).path("nickname").asText());
            assertEquals(before, api.approvedCall("GET", "/me", second, null, 200));
            api.approvedCall("POST", "/me/verification", first, "{\"role\":\"student\",\"sample\":\"real\"}", 400);
            api.approvedCall("POST", "/me/verification", first, "{\"role\":\"student\",\"sample\":\"demo\"}", 400);
            api.approvedCall("POST", "/me/verification", first,
                    "{\"role\":\"student\",\"sample\":\"demo\",\"accepted\":null}", 400);
            assertEquals("unverified", api.approvedCall("GET", "/me", first, null, 200).path("verification").asText());
            assertEquals("verified", api.approvedCall("POST", "/me/verification", first,
                    "{\"role\":\"student\",\"sample\":\"demo\",\"accepted\":true}", 200)
                    .path("verification").asText());
        }
    }

    @Test
    void failsToStartWithoutRepositoryAdapters() {
        BeanCreationException failure = assertThrows(BeanCreationException.class, () -> new ApiClient(false));
        assertInstanceOf(NoSuchBeanDefinitionException.class, failure.getMostSpecificCause());
    }
}
