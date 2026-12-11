package com.example.voie.exception;

import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.FieldError;
import com.example.voie.entity.dto.response.RateLimitErrorResponse;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Global exception handler for REST controllers (aligned with WH-BE).
 */
@RestControllerAdvice
@Slf4j
@RequiredArgsConstructor
public class GlobalExceptionHandle {

    private final PublicErrorMessageResolver publicErrorMessageResolver;

    private static final Map<String, String> FIELD_NAMES = Map.ofEntries(
            Map.entry("username", "Tên đăng nhập"),
            Map.entry("password", "Mật khẩu"),
            Map.entry("confirmPassword", "Xác nhận mật khẩu"),
            Map.entry("oldPassword", "Mật khẩu cũ"),
            Map.entry("newPassword", "Mật khẩu mới"),
            Map.entry("email", "Email"),
            Map.entry("fullName", "Họ tên"),
            Map.entry("phoneNumber", "Số điện thoại"),
            Map.entry("refreshToken", "Refresh token"),
            Map.entry("name", "Tên"),
            Map.entry("code", "Mã"),
            Map.entry("sku", "Mã SKU"),
            Map.entry("productSku", "Mã SKU sản phẩm"),
            Map.entry("variantSku", "Mã phân loại"),
            Map.entry("colorCode", "Mã màu sắc"),
            Map.entry("sizeCode", "Mã kích cỡ"),
            Map.entry("priceVnd", "Giá bán (VNĐ)"),
            Map.entry("stockQuantity", "Số lượng tồn kho"),
            Map.entry("imageUrl", "Đường dẫn ảnh"),
            Map.entry("reason", "Lý do mơ hồ"),
            Map.entry("ambiguousReason", "Lý do mơ hồ"),
            Map.entry("aliases", "Từ đồng nghĩa"),
            Map.entry("categoryId", "Mã nhóm sản phẩm"),
            Map.entry("categoryCode", "Mã danh mục"),
            Map.entry("status", "Trạng thái"),
            Map.entry("quantity", "Số lượng"),
            Map.entry("rawMessage", "Tin nhắn gốc"),
            Map.entry("rawProductText", "Tên sản phẩm gốc"),
            Map.entry("items", "Danh sách sản phẩm"),
            Map.entry("text", "Nội dung tin nhắn"),
            Map.entry("turns", "Danh sách lượt chat"),
            Map.entry("field", "Trường thông tin"),
            Map.entry("resource", "Tài nguyên"),
            Map.entry("action", "Hành động")
    );

    @ExceptionHandler(BaseException.class)
    public ResponseEntity<BaseResponse<Void>> handleBaseException(BaseException ex) {
        log.warn("{}: {} - errorCode={}", ex.getClass().getSimpleName(), ex.getMessage(), ex.getErrorCode());
        String publicMessage = publicErrorMessageResolver.resolve(ex.getErrorCode(), ex.getMessage());
        return ResponseEntity
                .status(ex.getStatus())
                .body(BaseResponse.error(ex.getErrorCode(), publicMessage, null));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<BaseResponse<Void>> handleMethodArgumentNotValidException(
            MethodArgumentNotValidException ex) {
        log.warn("Validation failed: {} field errors", ex.getBindingResult().getFieldErrorCount());

        List<FieldError> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> FieldError.builder()
                        .field(error.getField())
                        .message(toVietnameseValidationMessage(error.getField(), error.getDefaultMessage()))
                        .rejectedValue(isSensitiveField(error.getField()) ? null : error.getRejectedValue())
                        .build())
                .toList();

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(BaseResponse.error(ErrorCode.COM_001.getCode(), ErrorCode.COM_001.getMessage(), errors));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<BaseResponse<Void>> handleConstraintViolationException(
            ConstraintViolationException ex) {
        log.warn("Constraint violation: {} violations", ex.getConstraintViolations().size());

        List<FieldError> errors = ex.getConstraintViolations().stream()
                .map(violation -> FieldError.builder()
                        .field(violation.getPropertyPath().toString())
                        .message(toVietnameseValidationMessage(
                                violation.getPropertyPath().toString(), violation.getMessage()))
                        .rejectedValue(isSensitiveField(violation.getPropertyPath().toString())
                                ? null : violation.getInvalidValue())
                        .build())
                .toList();

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(BaseResponse.error(ErrorCode.COM_001.getCode(), ErrorCode.COM_001.getMessage(), errors));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<BaseResponse<Void>> handleHttpMessageNotReadableException(
            HttpMessageNotReadableException ex) {
        log.warn("Malformed JSON request: {}", ex.getMostSpecificCause().getMessage());
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(BaseResponse.error(ErrorCode.COM_003.getCode(), ErrorCode.COM_003.getMessage(), null));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<BaseResponse<Void>> handleMethodArgumentTypeMismatchException(
            MethodArgumentTypeMismatchException ex) {
        log.warn("Invalid request parameter: parameter={}, value={}", ex.getName(), ex.getValue());
        FieldError fieldError = FieldError.builder()
                .field(ex.getName())
                .message("Giá trị không đúng định dạng yêu cầu")
                .rejectedValue(ex.getValue())
                .build();
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(BaseResponse.error(ErrorCode.COM_001.getCode(), ErrorCode.COM_001.getMessage(), List.of(fieldError)));
    }

    @ExceptionHandler({MissingServletRequestParameterException.class, MissingRequestHeaderException.class})
    public ResponseEntity<BaseResponse<Void>> handleMissingRequestValue(Exception ex) {
        log.warn("Missing required request value: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(BaseResponse.error(ErrorCode.COM_013.getCode(), ErrorCode.COM_013.getMessage(), null));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<BaseResponse<Void>> handleNoResourceFound(NoResourceFoundException ex) {
        log.warn("Resource not found: {}", ex.getResourcePath());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(BaseResponse.error(ErrorCode.COM_004.getCode(), ErrorCode.COM_004.getMessage(), null));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<BaseResponse<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        log.warn("HTTP method not supported: {}", ex.getMethod());
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(BaseResponse.error(ErrorCode.COM_011.getCode(), ErrorCode.COM_011.getMessage(), null));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<BaseResponse<Void>> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex) {
        log.warn("Media type not supported: {}", ex.getContentType());
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(BaseResponse.error(ErrorCode.COM_012.getCode(), ErrorCode.COM_012.getMessage(), null));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<BaseResponse<Void>> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        log.warn("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(BaseResponse.error(ErrorCode.COM_005.getCode(), ErrorCode.COM_005.getMessage(), null));
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<BaseResponse<Void>> handleOptimisticLock(ObjectOptimisticLockingFailureException ex) {
        log.warn("Optimistic locking conflict: entity={}", ex.getPersistentClassName());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(BaseResponse.error(ErrorCode.COM_009.getCode(), ErrorCode.COM_009.getMessage(), null));
    }

    @ExceptionHandler({
            NullPointerException.class,
            java.util.NoSuchElementException.class,
            IllegalArgumentException.class,
            IllegalStateException.class,
            ArithmeticException.class,
            java.time.format.DateTimeParseException.class
    })
    public ResponseEntity<BaseResponse<Void>> handleBadRequestRuntime(RuntimeException ex) {
        log.warn("Bad request runtime: {}: {}", ex.getClass().getSimpleName(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(BaseResponse.error(ErrorCode.COM_001.getCode(), ErrorCode.COM_001.getMessage(), null));
    }

    @ExceptionHandler(InvalidDataAccessApiUsageException.class)
    public ResponseEntity<BaseResponse<Void>> handleInvalidDataAccess(InvalidDataAccessApiUsageException ex) {
        log.warn("Invalid data access: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(BaseResponse.error(ErrorCode.COM_001.getCode(), ErrorCode.COM_001.getMessage(), null));
    }

    @ExceptionHandler({AccessDeniedException.class, AuthorizationDeniedException.class})
    public ResponseEntity<BaseResponse<Void>> handleAccessDeniedException(Exception ex) {
        log.warn("Access denied: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(BaseResponse.error(ErrorCode.AUTH_003.getCode(), ErrorCode.AUTH_003.getMessage(), null));
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<RateLimitErrorResponse> handleRateLimitExceededException(
            RateLimitExceededException ex) {
        log.warn("Rate limit exceeded: {} - retry after: {}s", ex.getMessage(), ex.getRetryAfter());

        long resetTime = System.currentTimeMillis() / 1000 + (ex.getRetryAfter() != null ? ex.getRetryAfter() : 60L);
        RateLimitErrorResponse response = new RateLimitErrorResponse(
                ex.getErrorCode(),
                ex.getMessage(),
                ex.getRetryAfter(),
                null,
                0,
                resetTime
        );

        return ResponseEntity
                .status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(ex.getRetryAfter()))
                .body(response);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<BaseResponse<Void>> handleException(Exception ex) {
        log.error("Unexpected exception occurred: {}", ex.getMessage(), ex);
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(BaseResponse.error(ErrorCode.COM_002.getCode(), ErrorCode.COM_002.getMessage(), null));
    }

    private String toVietnameseValidationMessage(String field, String message) {
        String fieldName = FIELD_NAMES.getOrDefault(simpleFieldName(field), "Trường " + simpleFieldName(field));
        if (message == null || message.isBlank()) {
            return fieldName + " không hợp lệ";
        }

        String normalized = message.toLowerCase(Locale.ROOT);
        if (normalized.contains("must not be blank") || normalized.contains("must not be empty")
                || normalized.contains("must not be null") || normalized.contains("is required")
                || normalized.contains("cannot be blank") || normalized.contains("cannot be empty")
                || normalized.contains("not blank")) {
            return fieldName + " là bắt buộc";
        }
        if (normalized.contains("must be a well-formed email") || normalized.contains("invalid email")) {
            return fieldName + " không đúng định dạng email";
        }
        if (normalized.contains("must be greater than or equal to")) {
            return fieldName + " phải lớn hơn hoặc bằng giá trị tối thiểu cho phép";
        }
        if (normalized.contains("must be greater than") || normalized.contains("must be positive")) {
            return fieldName + " phải lớn hơn 0";
        }
        if (normalized.contains("must be less than or equal to")) {
            return fieldName + " vượt quá giá trị tối đa cho phép";
        }
        if (normalized.contains("size must be between") || normalized.contains("length must be between")
                || normalized.contains("must be between")
                || normalized.contains("size must be") || normalized.contains("must be at least")
                || normalized.contains("must not exceed") || normalized.contains("too long")) {
            return fieldName + " có độ dài không hợp lệ";
        }
        if (normalized.contains("must match") || normalized.contains("invalid format")
                || normalized.contains("invalid pattern")) {
            return fieldName + " không đúng định dạng";
        }
        if (containsVietnameseCharacter(message)) {
            return message;
        }
        return fieldName + " không hợp lệ";
    }

    private String simpleFieldName(String field) {
        if (field == null || field.isBlank()) {
            return "dữ liệu";
        }
        int dotIndex = field.lastIndexOf('.');
        return dotIndex >= 0 ? field.substring(dotIndex + 1) : field;
    }

    private boolean isSensitiveField(String field) {
        String normalized = field == null ? "" : field.toLowerCase(Locale.ROOT);
        return normalized.contains("password") || normalized.contains("token")
                || normalized.contains("otp") || normalized.contains("secret")
                || normalized.contains("apikey") || normalized.contains("api_key");
    }

    private boolean containsVietnameseCharacter(String value) {
        return value.matches(".*[À-ỹ].*");
    }
}
