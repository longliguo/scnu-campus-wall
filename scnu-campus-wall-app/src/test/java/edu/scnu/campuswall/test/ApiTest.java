package edu.scnu.campuswall.test;

import edu.scnu.campuswall.Application;
import edu.scnu.campuswall.api.dto.PostDTO.CategoryDTO;
import edu.scnu.campuswall.api.dto.PostDTO;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.web.client.RestClient;
import org.springframework.context.ConfigurableApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiTest {

    @Test
    void servesCampusCategoriesWithoutAnExplicitProfile() {
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(Application.class)
                .properties("server.address=127.0.0.1", "server.port=0")
                .run("--spring.profiles.default=test-memory")) {
            ServletWebServerApplicationContext webContext =
                    assertInstanceOf(ServletWebServerApplicationContext.class, context);
            int port = webContext.getWebServer().getPort();
            assertTrue(port > 0);
            PostDTO.CategoryDTO[] categories = RestClient.create().get()
                    .uri("http://127.0.0.1:" + port + "/api/v1/categories")
                    .retrieve().body(CategoryDTO[].class);
            assertEquals(6, categories.length);
        }
    }
}
