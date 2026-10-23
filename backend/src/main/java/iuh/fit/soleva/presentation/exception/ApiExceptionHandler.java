package iuh.fit.soleva.presentation.exception;

import iuh.fit.soleva.core.model.*;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import java.util.*;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(BusinessException.class)
    ResponseEntity<?> business(BusinessException ex) { return error(ex.getStatus(),ex.getCode(),ex.getMessage()); }
    @ExceptionHandler(CartVersionConflictException.class)
    ResponseEntity<?> conflict(CartVersionConflictException ex) {
        return ResponseEntity.status(409).body(Map.of("code","CART_VERSION_CONFLICT","message","Giỏ đã thay đổi; tải lại giỏ trước khi sửa",
                "expectedCartVersion",ex.getExpectedVersion(),"actualCartVersion",ex.getActualVersion()));
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<?> validation(MethodArgumentNotValidException ex) {
        Map<String,String> fields=new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(e -> fields.putIfAbsent(e.getField(),Objects.toString(e.getDefaultMessage(),"Không hợp lệ")));
        return ResponseEntity.badRequest().body(Map.of("code","VALIDATION_ERROR","message","Kiểm tra dữ liệu nhập","fields",fields));
    }
    @ExceptionHandler({IllegalArgumentException.class,HttpMessageNotReadableException.class,HandlerMethodValidationException.class,
            MethodArgumentTypeMismatchException.class,MissingServletRequestParameterException.class})
    ResponseEntity<?> invalid(Exception ex) { return error(400,"INVALID_REQUEST","Dữ liệu hoặc tham số không hợp lệ"); }
    @ExceptionHandler({DataIntegrityViolationException.class,OptimisticLockingFailureException.class,CannotAcquireLockException.class})
    ResponseEntity<?> databaseConflict(Exception ex) { return error(409,"DATA_CONFLICT","Dữ liệu trùng hoặc đã thay đổi; hãy tải lại và thử lại"); }
    private ResponseEntity<?> error(int status,String code,String message) {
        return ResponseEntity.status(status).body(Map.of("code",code,"message",message));
    }
}
