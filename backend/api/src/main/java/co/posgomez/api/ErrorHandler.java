package co.posgomez.api;

import co.posgomez.application.NotFoundException;
import co.posgomez.application.security.AuthenticationFailedException;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.security.OutOfScopeException;
import co.posgomez.domain.security.PermissionDeniedException;
import co.posgomez.application.security.LoginThrottle;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import co.posgomez.api.monitoring.ErrorLog;
import co.posgomez.api.monitoring.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Translates business exceptions to HTTP responses (RFC 9457). Errors are never hidden: Spring's own errors
 * (validation, malformed JSON…) keep their 4xx status, and anything unexpected answers 500 with the request id,
 * is written to the log with its stack trace and counted for monitoring.
 */
@RestControllerAdvice
class ErrorHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ErrorHandler.class);

    private final ErrorLog errors;

    ErrorHandler(ErrorLog errors) {
        this.errors = errors;
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception e, HttpServletRequest request) {
        String id = RequestIdFilter.current();
        log.error("Error inesperado en {} {} (solicitud {})", request.getMethod(), request.getRequestURI(), id, e);
        errors.record(id, e, request.getRequestURI());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "Ocurrió un error inesperado. Si se repite, informa este código: " + id);
        problem.setProperty("requestId", id);
        return problem;
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(AuthenticationFailedException.class)
    ProblemDetail authentication(AuthenticationFailedException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, e.getMessage());
    }

    @ExceptionHandler(LoginThrottle.TooManyAttemptsException.class)
    ResponseEntity<ProblemDetail> tooManyAttempts(LoginThrottle.TooManyAttemptsException e) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1, e.retryAfter().toSeconds())))
                .body(ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, e.getMessage()));
    }

    @ExceptionHandler(PermissionDeniedException.class)
    ProblemDetail permissionDenied(PermissionDeniedException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, e.getMessage());
    }

    /** Resource of another branch: 404 so its existence is not revealed. */
    @ExceptionHandler(OutOfScopeException.class)
    ProblemDetail outOfScope(OutOfScopeException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "No encontrado");
    }

    @ExceptionHandler(BusinessRuleException.class)
    ProblemDetail businessRule(BusinessRuleException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }
}
