package com.spendwise.exception;

import com.spendwise.dto.ErrorResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.stream.Collectors;

/**
 * Every error body is exactly {"detail": "<string>"}.
 * Validation failures → HTTP 422 with all messages joined by "; ".
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    // ── Bean Validation (422) ────────────────────────────────

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {

        String detail = ex.getBindingResult().getAllErrors().stream()
                .map(err -> {
                    // Prefer field-level messages; fall back to global object messages
                    return err.getDefaultMessage();
                })
                .collect(Collectors.joining("; "));

        return ResponseEntity.unprocessableEntity()
                .body(new ErrorResponse(detail.isBlank() ? "Validation failed" : detail));
    }

    // ── Auth failure (401) ────────────────────────────────────

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<ErrorResponse> handleAuth(AuthException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ErrorResponse(ex.getMessage()));
    }

    // ── Not found (404) ───────────────────────────────────────

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse(ex.getMessage()));
    }

    // ── Business rule violation (400) ─────────────────────────

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(BusinessException ex) {
        return ResponseEntity.badRequest()
                .body(new ErrorResponse(ex.getMessage()));
    }

    // ── Forbidden (403) ───────────────────────────────────────

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ErrorResponse> handleForbidden(ForbiddenException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(new ErrorResponse(ex.getMessage()));
    }

    // ── Conflict (409) ────────────────────────────────────────

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ErrorResponse> handleConflict(ConflictException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(ex.getMessage()));
    }

    /**
     * MySQL FK RESTRICT violation when deleting an account/category that has
     * referencing transactions.  Parse the constraint name from the JDBC error
     * message to give a specific detail.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex) {
        String cause = ex.getMostSpecificCause().getMessage();
        String detail;
        if (cause != null && cause.contains("fk_transactions_account")) {
            detail = "Cannot delete account with existing transactions";
        } else if (cause != null && cause.contains("fk_transactions_category")) {
            detail = "Cannot delete category with existing transactions";
        } else if (cause != null && cause.contains("fk_budgets_category")) {
            detail = "Cannot delete category with existing budgets";
        } else if (cause != null && cause.contains("uk_budgets_user_category_month_year")) {
            detail = "Budget already exists for this category and month";
        } else {
            detail = "Cannot complete operation: referenced by other records";
        }
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(detail));
    }

    // ── Fallback (500) ────────────────────────────────────────

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleAll(Exception ex) {
        logger.error("Unhandled exception", ex);
        return ResponseEntity.internalServerError()
                .body(new ErrorResponse("Internal server error"));
    }
}
