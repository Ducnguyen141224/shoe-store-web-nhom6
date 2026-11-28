package iuh.fit.soleva.presentation.controller;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import iuh.fit.soleva.presentation.exception.GlobalExceptionHandler;
import org.apache.catalina.connector.ClientAbortException;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;

import java.io.IOException;
import java.net.SocketException;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/assistant/conversation");

    @Test void disconnectedBrowserDoesNotProduceAnErrorLogOrAnotherResponseBody() throws Exception {
        Logger logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        Level previous = logger.getLevel();
        var appender = new ListAppender<ILoggingEvent>(); appender.start(); logger.addAppender(appender); logger.setLevel(Level.DEBUG);
        try {
            var error = new AsyncRequestNotUsableException("ServletOutputStream failed to write",
                    new ClientAbortException(new IOException("An established connection was aborted by the software in your host machine")));
            assertThat(handler.handleGeneralException(error,request)).isNull();
            assertThat(appender.list).noneMatch(event -> event.getLevel().isGreaterOrEqual(Level.ERROR));
            assertThat(appender.list).anyMatch(event -> event.getLevel() == Level.DEBUG);
        } finally { logger.detachAppender(appender); logger.setLevel(previous); appender.stop(); }
    }

    @Test void nestedClientAbortAndBrokenPipeAreHandledWithoutWritingMoreJson() throws Exception {
        for (Exception error : List.of(new IllegalStateException("response failed",new ClientAbortException()),
                new IOException("Broken pipe"),new IOException("Connection reset by peer"))) {
            assertThat(handler.handleGeneralException(error,request)).isNull();
        }
    }

    @Test void unrelatedIoFailureStillReturnsGenericServerError() throws Exception {
        var response = handler.handleGeneralException(new IOException("private filesystem path"),request);
        assertThat(response.getStatus()).isEqualTo(500);
        assertThat(response.getProperties()).containsEntry("code","INTERNAL_SERVER_ERROR");
        assertThat(response.getDetail()).doesNotContain("private filesystem path");
    }

    @Test void aiAndDatabaseConnectionFailuresAreNotMistakenForBrowserDisconnects() throws Exception {
        for (Exception error : List.of(new ResourceAccessException("AI provider failed",new SocketException("Connection reset by peer")),
                new DataAccessResourceFailureException("Database unavailable",new IOException("Broken pipe")))) {
            assertThat(handler.handleGeneralException(error,request).getStatus()).isEqualTo(500);
        }
    }

    @Test void securityAndHttpStatusExceptionsStillReachTheirOwnResolvers() {
        for (Exception error : List.of(new AccessDeniedException("forbidden"),
                new AccessDeniedException("forbidden",new IOException("Broken pipe")),
                new AuthenticationCredentialsNotFoundException("login required"),new ErrorResponseException(HttpStatus.NOT_FOUND))) {
            assertThatThrownBy(() -> handler.handleGeneralException(error,request)).isSameAs(error);
        }
    }

    @RestController static class FailingController {
        @GetMapping("/test/disconnected") public String disconnected() throws IOException {
            throw new AsyncRequestNotUsableException("Response no longer usable",new ClientAbortException());
        }
        @GetMapping("/test/server-error") public String serverError() { throw new IllegalStateException("private error details"); }
    }

    @Test void mvcDoesNotAppendProblemDetailToAnUnusableResponse() throws Exception {
        MockMvcBuilders.standaloneSetup(new FailingController()).setControllerAdvice(handler).build()
                .perform(get("/test/disconnected")).andExpect(content().string(""));
    }

    @Test void mvcKeepsReturning500ForActualServerFailures() throws Exception {
        MockMvcBuilders.standaloneSetup(new FailingController()).setControllerAdvice(handler).build()
                .perform(get("/test/server-error")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.detail").value("Đã có lỗi xảy ra trên hệ thống máy chủ."));
    }
}
