package edu.scnu.campuswall.test;

import edu.scnu.campuswall.api.dto.user.PostDTO.PostCategoryResponseDTO;
import edu.scnu.campuswall.Application;
import edu.scnu.campuswall.test.support.MemoryTestApplication;
import edu.scnu.campuswall.domain.post.service.IPostQueryService;
import edu.scnu.campuswall.domain.post.service.impl.PostQueryServiceImpl;
import edu.scnu.campuswall.trigger.http.user.InteractionController;
import edu.scnu.campuswall.trigger.http.user.PostController;
import edu.scnu.campuswall.trigger.http.user.ProfileController;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.WebApplicationType;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.web.client.RestClient;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiTest {

    @Test
    void registersBusinessEndpointsWithAnotherProfileWhenAdaptersAreProvided() {
        new ApplicationContextRunner()
                .withUserConfiguration(MemoryTestApplication.class)
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.profiles.active=custom")
                .run((AssertableApplicationContext context) -> {
                    assertNull(context.getStartupFailure());
                    assertNotNull(context.getBean(ProfileController.class));
                    assertNotNull(context.getBean(PostController.class));
                    assertNotNull(context.getBean(InteractionController.class));
                    assertInstanceOf(PostQueryServiceImpl.class, context.getBean(IPostQueryService.class));
                });
    }

    @Test
    void failsToStartWhenDatabaseConfigurationIsMissing() {
        BeanCreationException failure = assertThrows(BeanCreationException.class, () -> {
            try (ConfigurableApplicationContext context = new SpringApplicationBuilder(Application.class)
                    .web(WebApplicationType.NONE)
                    .run("--spring.profiles.active=local", "--spring.datasource.url=", "--spring.datasource.driver-class-name=")) {
                assertNotNull(context);
            }
        });
        assertTrue(failure.getMostSpecificCause().getMessage().contains("Failed to determine a suitable driver class"));
    }

    @Test
    void servesCampusCategoriesWithoutAnExplicitProfile() {
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(MemoryTestApplication.class)
                .properties("server.address=127.0.0.1", "server.port=0",
                        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration")
                .run()) {
            ServletWebServerApplicationContext webContext =
                    assertInstanceOf(ServletWebServerApplicationContext.class, context);
            int port = webContext.getWebServer().getPort();
            assertTrue(port > 0);
            PostCategoryResponseDTO[] categories = RestClient.create().get()
                    .uri("http://127.0.0.1:" + port + "/api/v1/categories")
                    .retrieve().body(PostCategoryResponseDTO[].class);
            assertEquals(7, categories.length);
        }
    }
}
