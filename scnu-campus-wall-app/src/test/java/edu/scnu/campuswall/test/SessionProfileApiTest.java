package edu.scnu.campuswall.test;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SessionProfileApiTest {
    @Test
    void isolatesProfilesAndSimulatesVerification() throws Exception {
        try (ApiClient api = new ApiClient(true)) {
            api.call("GET", "/me", "invalid", null, 401);
            String first = api.login("student-a");
            String second = api.login("student-b");
            assertNotEquals(first, second);
            JsonNode before = api.call("GET", "/me", second, null, 200);
            api.call("PATCH", "/me", first, "{\"nickname\":\"南海同学\"}", 200);
            assertEquals("南海同学", api.call("GET", "/me", first, null, 200).path("nickname").asText());
            assertEquals(before, api.call("GET", "/me", second, null, 200));
            api.call("POST", "/me/verification", first, "{\"role\":\"student\",\"sample\":\"real\"}", 400);
            assertEquals("verified", api.call("POST", "/me/verification", first,
                    "{\"role\":\"student\",\"sample\":\"demo\",\"accepted\":true}", 200)
                    .path("verification").asText());
        }
    }

    @Test
    void localSessionRouteIsAbsentByDefault() throws Exception {
        try (ApiClient api = new ApiClient(false)) {
            api.call("POST", "/dev/sessions", null, "{\"account\":\"student-a\"}", 404);
        }
    }
}
