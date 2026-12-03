package com.classos.common.error;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.classos.common.web.TraceIdFilter;

import jakarta.validation.ConstraintViolationException;

/**
 * Chuyển mọi lỗi thành Problem Details (RFC 9457) với mã {@code code} ổn định và {@code traceId}.
 * Không bao giờ trả stacktrace, SQL hay tên ràng buộc ra ngoài; chi tiết chỉ ghi vào log kèm traceId.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(ApiException.class)
	ResponseEntity<Object> handleApiException(ApiException ex, WebRequest request) {
		ErrorCode code = ex.getErrorCode();
		ProblemDetail body = problem(code, ex.getMessage());
		return ResponseEntity.status(code.status()).body(body);
	}

	@ExceptionHandler(ConstraintViolationException.class)
	ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException ex, WebRequest request) {
		ProblemDetail body = problem(ErrorCode.VALIDATION_FAILED, ErrorCode.VALIDATION_FAILED.title());
		List<Map<String, String>> errors = ex.getConstraintViolations().stream()
				.map(violation -> Map.of(
						"field", violation.getPropertyPath().toString(),
						"message", String.valueOf(violation.getMessage())))
				.toList();
		body.setProperty("errors", errors);
		return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
	}

	@ExceptionHandler(DuplicateKeyException.class)
	ResponseEntity<Object> handleDuplicateKey(DuplicateKeyException ex, WebRequest request) {
		// Không trả tên ràng buộc hay giá trị trùng ra ngoài; chi tiết chỉ nằm trong log.
		log.warn("Vi phạm ràng buộc duy nhất", ex);
		ProblemDetail body = problem(ErrorCode.RESOURCE_CONFLICT, ErrorCode.RESOURCE_CONFLICT.title());
		return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
	}

	// Lỗi từ Spring Security ném bên trong controller/method security (sau này, TASK-008) không được rơi vào nhánh 500.
	@ExceptionHandler(AccessDeniedException.class)
	ResponseEntity<Object> handleAccessDenied(AccessDeniedException ex, WebRequest request) {
		ProblemDetail body = problem(ErrorCode.ACCESS_DENIED, ErrorCode.ACCESS_DENIED.title());
		return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
	}

	@ExceptionHandler(AuthenticationException.class)
	ResponseEntity<Object> handleAuthentication(AuthenticationException ex, WebRequest request) {
		ProblemDetail body = problem(ErrorCode.UNAUTHENTICATED, ErrorCode.UNAUTHENTICATED.title());
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(body);
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
		log.error("Lỗi không lường trước", ex);
		ProblemDetail body = problem(ErrorCode.INTERNAL_ERROR, "Đã xảy ra lỗi hệ thống. Vui lòng thử lại hoặc liên hệ hỗ trợ kèm mã truy vết.");
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ProblemDetail body = problem(ErrorCode.VALIDATION_FAILED, ErrorCode.VALIDATION_FAILED.title());
		List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
				.map(fieldError -> Map.of(
						"field", fieldError.getField(),
						"message", String.valueOf(fieldError.getDefaultMessage())))
				.toList();
		body.setProperty("errors", errors);
		return handleExceptionInternal(ex, body, headers, HttpStatus.BAD_REQUEST, request);
	}

	@Override
	protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ProblemDetail body = problem(ErrorCode.VALIDATION_FAILED, ErrorCode.VALIDATION_FAILED.title());
		return handleExceptionInternal(ex, body, headers, HttpStatus.BAD_REQUEST, request);
	}

	/**
	 * Mọi lỗi do framework tự xử lý (JSON hỏng, sai phương thức, không có đường dẫn...) đi qua đây:
	 * bổ sung {@code code} và {@code traceId} để mọi phản hồi lỗi có cùng hình dạng.
	 */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
			HttpStatusCode statusCode, WebRequest request) {
		// Lỗi do framework (405, 404, 415...) đến đây với body null; lấy ProblemDetail của chính exception.
		if (body == null && ex instanceof ErrorResponse errorResponse) {
			body = errorResponse.getBody();
		}
		if (body instanceof ProblemDetail problemDetail) {
			if (problemDetail.getProperties() == null || !problemDetail.getProperties().containsKey("code")) {
				problemDetail.setProperty("code", codeFor(statusCode).name());
			}
			enrichWithTraceId(problemDetail);
		}
		return super.handleExceptionInternal(ex, body, headers, statusCode, request);
	}

	private static ErrorCode codeFor(HttpStatusCode status) {
		return switch (status.value()) {
			case 400 -> ErrorCode.MALFORMED_REQUEST;
			case 404 -> ErrorCode.RESOURCE_NOT_FOUND;
			case 405 -> ErrorCode.METHOD_NOT_ALLOWED;
			case 415 -> ErrorCode.UNSUPPORTED_MEDIA_TYPE;
			default -> status.is5xxServerError() ? ErrorCode.INTERNAL_ERROR : ErrorCode.REQUEST_REJECTED;
		};
	}

	private static ProblemDetail problem(ErrorCode code, String detail) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), detail);
		problem.setTitle(code.title());
		problem.setProperty("code", code.name());
		enrichWithTraceId(problem);
		return problem;
	}

	private static void enrichWithTraceId(ProblemDetail problem) {
		String traceId = MDC.get(TraceIdFilter.MDC_KEY);
		if (traceId != null) {
			problem.setProperty("traceId", traceId);
		}
	}

}
