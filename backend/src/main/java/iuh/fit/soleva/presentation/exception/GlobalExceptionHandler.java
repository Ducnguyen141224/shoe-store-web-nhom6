package iuh.fit.soleva.presentation.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.util.DisconnectedClientHelper;

@Slf4j
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class GlobalExceptionHandler {
    private static final DisconnectedClientHelper disconnectedClients =
            new DisconnectedClientHelper(GlobalExceptionHandler.class.getName() + ".disconnected");

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGeneralException(Exception ex, HttpServletRequest request) throws Exception {
        if (ex instanceof AccessDeniedException
                || ex instanceof AuthenticationException
                || ex instanceof ErrorResponseException) {
            throw ex;
        }
        // A closed response cannot accept another JSON body. Keep diagnostics at DEBUG/TRACE.
        if (disconnectedClients.checkAndLogClientDisconnectedException(ex)) return null;
        log.error("Unhandled server exception at {}", request.getRequestURI(), ex);
        var result = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "Đã có lỗi xảy ra trên hệ thống máy chủ.");
        result.setProperty("code", "INTERNAL_SERVER_ERROR");
        return result;
    }
}
