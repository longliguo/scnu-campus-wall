package edu.scnu.campuswall.test;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.trigger.http.GlobalHttpExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.util.List;
class TriggerBoundaryTest {
    @Test void logsCauseAndSuppressedWithoutExceptionMessages() {
        ch.qos.logback.classic.Logger logger = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(GlobalHttpExceptionHandler.class);
        ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender = new ch.qos.logback.core.read.ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            IllegalStateException failure = new IllegalStateException("private-message", new IllegalArgumentException("private-cause"));
            failure.addSuppressed(new java.io.IOException("private-suppressed"));
            failure.getCause().addSuppressed(failure);
            new GlobalHttpExceptionHandler().unexpected(failure);
            assertEquals(1, appender.list.size());
            ch.qos.logback.classic.spi.IThrowableProxy trace = appender.list.get(0).getThrowableProxy();
            assertNotNull(trace);
            String logs = appender.list.get(0).getFormattedMessage()
                    + ch.qos.logback.classic.spi.ThrowableProxyUtil.asString(trace);
            assertTrue(logs.contains("java.lang.IllegalArgumentException"));
            assertTrue(logs.contains("java.io.IOException"));
            assertFalse(logs.contains("private-"));
        } finally { logger.detachAppender(appender); appender.stop(); }
    }
    @Test void logsDatabaseDiagnosticCodesWithoutRawSqlMessages() {
        ch.qos.logback.classic.Logger logger = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(GlobalHttpExceptionHandler.class);
        ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender = new ch.qos.logback.core.read.ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            java.sql.SQLException database = new java.sql.SQLException("private-sql-message", "42S22", 1054);
            new GlobalHttpExceptionHandler().unexpected(new IllegalStateException("private-wrapper", database));
            assertEquals(1, appender.list.size());
            ch.qos.logback.classic.spi.IThrowableProxy trace = appender.list.get(0).getThrowableProxy();
            assertNotNull(trace);
            String logs = ch.qos.logback.classic.spi.ThrowableProxyUtil.asString(trace);
            assertTrue(logs.contains("42S22"));
            assertTrue(logs.contains("1054"));
            assertTrue(logs.contains("数据库字段不存在"));
            assertFalse(logs.contains("private-"));
        } finally { logger.detachAppender(appender); appender.stop(); }
    }
    @Test void logsExplicitServerFailuresAndPreservesTheirStatus() {
        ch.qos.logback.classic.Logger logger = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(GlobalHttpExceptionHandler.class);
        ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender = new ch.qos.logback.core.read.ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            GlobalHttpExceptionHandler handler = new GlobalHttpExceptionHandler();
            assertEquals(504, handler.queryTimeout(new org.springframework.dao.QueryTimeoutException("private-timeout")).getStatusCode().value());
            assertEquals(503, handler.searchUnavailable(new edu.scnu.campuswall.domain.post.exception.SearchUnavailableException("private-search")).getStatusCode().value());
            assertEquals(2, appender.list.size());
            for (ch.qos.logback.classic.spi.ILoggingEvent event : appender.list) {
                assertEquals(ch.qos.logback.classic.Level.ERROR, event.getLevel());
                assertNotNull(event.getThrowableProxy());
                assertFalse(ch.qos.logback.classic.spi.ThrowableProxyUtil.asString(event.getThrowableProxy()).contains("private-"));
            }
        } finally { logger.detachAppender(appender); appender.stop(); }
    }
    @RestController static class Probe {
        @GetMapping("/failure") String failure() { throw new IllegalStateException("internal detail"); }
        @GetMapping("/probe") String probe(@RequestParam int size) { return "ok"; }
    }
    @Test void invalidBindingUsesErrorContract() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new Probe()).setControllerAdvice(new GlobalHttpExceptionHandler()).build();
        mvc.perform(get("/probe").param("size", "bad")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").exists());
    }
    @Test void preservesMethodStatusAndHidesUnexpectedErrorDetails() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new Probe()).setControllerAdvice(new GlobalHttpExceptionHandler()).build();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/probe"))
                .andExpect(status().isMethodNotAllowed()).andExpect(jsonPath("$.message").exists());
        mvc.perform(get("/failure")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("系统繁忙，请稍后重试"));
    }
    @Test void fallbackPreservesFrameworkErrorStatus() {
        org.springframework.web.ErrorResponseException error = new org.springframework.web.ErrorResponseException(org.springframework.http.HttpStatus.NOT_ACCEPTABLE);
        assertEquals(406, new GlobalHttpExceptionHandler().unexpected(error).getStatusCode().value());
        assertNotNull(new GlobalHttpExceptionHandler().unexpected(error).getBody());
    }
    @Test void contactRequiresAuthenticatedDetail() throws Exception {
        PostAggregate post = PostAggregate.publish("a", new edu.scnu.campuswall.domain.post.model.valobj.CategoryVO("life", "分享生活", true), "正文", List.of(), "qq", "12345");
        assertEquals("", post.visibleContactAccount(null, true));
        assertEquals("", post.visibleContactAccount("a", false));
        assertEquals("12345", post.visibleContactAccount("a", true));
    }
}
