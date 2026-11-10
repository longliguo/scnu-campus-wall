package edu.scnu.campuswall.test;

import edu.scnu.campuswall.Application;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiTest {

    @Test
    void startsApplication() {
        try (var context = new SpringApplicationBuilder(Application.class)
                .properties("server.address=127.0.0.1", "server.port=0")
                .run()) {
            var webContext = assertInstanceOf(ServletWebServerApplicationContext.class, context);
            assertTrue(webContext.getWebServer().getPort() > 0);
        }
    }
}
