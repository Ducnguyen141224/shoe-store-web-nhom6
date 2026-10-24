package iuh.fit.soleva.presentation.exception;

import iuh.fit.soleva.core.service.OrderNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public ProblemDetail responseStatus(org.springframework.web.server.ResponseStatusException e) {
        return ProblemDetail.forStatusAndDetail(e.getStatusCode(),
                e.getReason() == null ? "Yêu cầu không hợp lệ." : e.getReason());
    }

    @ExceptionHandler({
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
            org.springframework.http.converter.HttpMessageNotReadableException.class,
            org.springframework.web.bind.MissingRequestHeaderException.class})
    public ProblemDetail malformed(Exception e) {
        var result = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,"Yêu cầu thiếu hoặc sai định dạng.");
        result.setProperty("code","INVALID_REQUEST");
        return result;
    }
    @ExceptionHandler(iuh.fit.soleva.core.service.OrderConflictException.class)
    public ProblemDetail conflict(iuh.fit.soleva.core.service.OrderConflictException e) {
        var result = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,e.getMessage());
        result.setProperty("code",e.getCode());
        return result;
    }

    @ExceptionHandler(org.springframework.web.bind.MethodArgumentNotValidException.class)
    public ProblemDetail validation(org.springframework.web.bind.MethodArgumentNotValidException e) {
        var result = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,"Thông tin không hợp lệ.");
        result.setProperty("code","VALIDATION_ERROR");
        result.setProperty("fieldErrors",e.getBindingResult().getFieldErrors().stream()
                .map(error -> java.util.Map.of("field",error.getField(),"message",java.util.Objects.toString(error.getDefaultMessage(),"Không hợp lệ"))).toList());
        return result;
    }

    @ExceptionHandler({org.springframework.dao.DataIntegrityViolationException.class,org.springframework.dao.ConcurrencyFailureException.class})
    public ProblemDetail dataConflict(Exception e) {
        var result = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,"Dữ liệu đã thay đổi. Hãy tải lại.");
        result.setProperty("code","DATA_CONFLICT");
        return result;
    }

    @ExceptionHandler(OrderNotFoundException.class)
    public ProblemDetail handleOrderNotFound(OrderNotFoundException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                exception.getMessage()
        );

        problem.setTitle("Không tìm thấy đơn hàng");
        problem.setProperty("code", "ORDER_NOT_FOUND");

        return problem;
    }
}
