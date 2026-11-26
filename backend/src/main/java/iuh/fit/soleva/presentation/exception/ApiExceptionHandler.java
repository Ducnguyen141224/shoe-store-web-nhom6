package iuh.fit.soleva.presentation.exception;

import iuh.fit.soleva.core.model.CartVersionConflictException;
import iuh.fit.soleva.core.service.CategoryException;
import iuh.fit.soleva.core.service.ProductException;
import iuh.fit.soleva.core.service.VariantException;
import iuh.fit.soleva.core.service.CatalogException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiExceptionHandler {
    @ExceptionHandler(ApiException.class)
    public ProblemDetail account(ApiException e) { return problem(e.getStatus(),e.getCode(),e.getMessage()); }
    @ExceptionHandler(iuh.fit.soleva.core.model.BusinessException.class)
    public ProblemDetail business(iuh.fit.soleva.core.model.BusinessException e) {
        var result=ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(e.getStatus()),e.getMessage());
        result.setProperty("code",e.getCode()); return result;
    }

    @ExceptionHandler(InsufficientStockException.class)
    public ProblemDetail insufficientStock(InsufficientStockException ex) {
        var result = problem(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK", ex.getMessage());
        result.setProperty("variantId", ex.getVariantId());
        result.setProperty("sku", ex.getSku());
        result.setProperty("requestedQuantity", ex.getRequestedQuantity());
        result.setProperty("availableStock", ex.getAvailableStock());
        return result;
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail resourceNotFound(ResourceNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler(InvalidPaymentStateException.class)
    public ProblemDetail invalidPaymentState(InvalidPaymentStateException ex) {
        return problem(HttpStatus.BAD_REQUEST, "INVALID_PAYMENT_STATE", ex.getMessage());
    }

    @ExceptionHandler(CartVersionConflictException.class)
    public ProblemDetail cartVersionConflict(CartVersionConflictException ex) {
        var result = problem(HttpStatus.CONFLICT, "STALE_CART", "Giỏ hàng đã thay đổi. Vui lòng tải lại.");
        result.setProperty("expectedVersion", ex.getExpectedVersion());
        result.setProperty("actualVersion", ex.getActualVersion());
        return result;
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ProblemDetail missingHeader(MissingRequestHeaderException ex) {
        var result = problem(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "Thiếu header '" + ex.getHeaderName() + "'.");
        result.setProperty("header", ex.getHeaderName());
        return result;
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ProblemDetail noResource(NoResourceFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "NOT_FOUND", "Không tìm thấy tài nguyên.");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ProblemDetail methodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return problem(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "Phương thức HTTP không được hỗ trợ.");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ProblemDetail mediaTypeNotSupported(HttpMediaTypeNotSupportedException ex) {
        return problem(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", "Định dạng dữ liệu không được hỗ trợ.");
    }

    @ExceptionHandler(iuh.fit.soleva.core.service.OrderNotFoundException.class)
    public ProblemDetail orderNotFound(Exception exception) {
        return problem(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Không tìm thấy đơn hàng.");
    }

    @ExceptionHandler(iuh.fit.soleva.core.service.OrderConflictException.class)
    public ProblemDetail orderConflict(iuh.fit.soleva.core.service.OrderConflictException exception) {
        return problem(HttpStatus.CONFLICT, exception.getCode(), exception.getMessage());
    }

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public ProblemDetail responseStatus(org.springframework.web.server.ResponseStatusException exception) {
        return ProblemDetail.forStatusAndDetail(exception.getStatusCode(), exception.getReason() == null ? "Yêu cầu không hợp lệ." : exception.getReason());
    }

    @ExceptionHandler(CatalogException.class)
    public ProblemDetail catalog(CatalogException exception) {
        var result = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(exception.getStatus()), exception.getMessage());
        result.setProperty("code", exception.getCode());
        return result;
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ProblemDetail uploadTooLarge(Exception exception) {
        return problem(HttpStatus.PAYLOAD_TOO_LARGE, "IMAGE_TOO_LARGE", "Mỗi ảnh tối đa 8 MB; yêu cầu tối đa 9 MB.");
    }

    @ExceptionHandler(VariantException.class)
    public ProblemDetail variant(VariantException exception) {
        var result = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(exception.getStatus()), exception.getMessage());
        result.setProperty("code", exception.getCode());
        return result;
    }

    @ExceptionHandler(ProductException.class)
    public ProblemDetail product(ProductException exception) {
        HttpStatus status = switch (exception.getReason()) {
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case INVALID_PRICE, VERSION_REQUIRED, INVALID_FILTER -> HttpStatus.BAD_REQUEST;
            case RELATED_SCHEMA_NOT_READY -> HttpStatus.SERVICE_UNAVAILABLE;
            default -> HttpStatus.CONFLICT;
        };
        String code = switch (exception.getReason()) {
            case NOT_FOUND -> "PRODUCT_NOT_FOUND";
            case DUPLICATE_CODE -> "DUPLICATE_PRODUCT_CODE";
            case DUPLICATE_SLUG -> "DUPLICATE_PRODUCT_SLUG";
            default -> exception.getReason().name();
        };
        var result = problem(status, code, exception.getMessage());
        if (!exception.getMissingFields().isEmpty()) result.setProperty("missingFields", exception.getMissingFields());
        return result;
    }

    @ExceptionHandler({OptimisticLockingFailureException.class, PessimisticLockingFailureException.class})
    public ProblemDetail concurrentUpdate(Exception exception) {
        return problem(HttpStatus.CONFLICT, "CONCURRENT_UPDATE", "Dữ liệu đang thay đổi. Vui lòng tải lại.");
    }

    @ExceptionHandler(CategoryException.class)
    public ProblemDetail category(CategoryException exception) {
        boolean missing = exception.getReason() == CategoryException.Reason.NOT_FOUND;
        return problem(missing ? HttpStatus.NOT_FOUND : HttpStatus.CONFLICT,
                missing ? "CATEGORY_NOT_FOUND" : exception.getReason().name(), exception.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail validation(MethodArgumentNotValidException exception) {
        var errors = new LinkedHashMap<String, String>();
        exception.getBindingResult().getFieldErrors().forEach(error ->
                errors.putIfAbsent(error.getField(), error.getDefaultMessage()));

        var result = problem(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Dữ liệu không hợp lệ.");
        result.setProperty("fieldErrors", errors);
        return result;
    }

    @ExceptionHandler({ConstraintViolationException.class, HandlerMethodValidationException.class,
            MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class, org.springframework.web.multipart.support.MissingServletRequestPartException.class})
    public ProblemDetail invalidInput(Exception exception) {
        if (exception instanceof MethodArgumentTypeMismatchException mismatch) {
            Class<?> expected = mismatch.getRequiredType();
            boolean integer = expected == Long.class || expected == long.class || expected == Integer.class || expected == int.class;
            var result = problem(HttpStatus.BAD_REQUEST, "INVALID_INPUT",
                    "Tham số '" + mismatch.getName() + "' " + (integer ? "phải là số nguyên." : "không đúng kiểu dữ liệu."));
            result.setProperty("parameter", mismatch.getName());
            return result;
        }
        if (exception instanceof MissingServletRequestParameterException missing) {
            var result = problem(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "Thiếu tham số '" + missing.getParameterName() + "'.");
            result.setProperty("parameter", missing.getParameterName());
            return result;
        }
        if (exception instanceof org.springframework.web.multipart.support.MissingServletRequestPartException missing) {
            var result = problem(HttpStatus.BAD_REQUEST, "INVALID_INPUT",
                    "Thiếu phần dữ liệu '" + missing.getRequestPartName() + "'. Hãy chọn file ảnh trong form-data khi upload.");
            result.setProperty("part", missing.getRequestPartName());
            return result;
        }
        return problem(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "Tham số hoặc nội dung yêu cầu không hợp lệ.");
    }

    // Unique constraint ở database vẫn bảo vệ khi hai request tạo cùng mã/slug đồng thời.
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail databaseConflict(DataIntegrityViolationException exception) {
        return problem(HttpStatus.CONFLICT, "DATA_CONFLICT",
                "Dữ liệu bị trùng hoặc còn được tham chiếu. Vui lòng tải lại danh sách.");
    }

    private ProblemDetail problem(HttpStatus status, String code, String detail) {
        ProblemDetail result = ProblemDetail.forStatusAndDetail(status, detail);
        result.setProperty("code", code);
        return result;
    }
}
