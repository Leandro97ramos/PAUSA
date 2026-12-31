package com.pausa.api.shared.infrastructure.adapter.in.web;

import com.pausa.api.sales.domain.exception.SaleValidationException;
import com.pausa.api.shared.domain.exception.ConflictException;
import com.pausa.api.shared.domain.exception.DomainException;
import com.pausa.api.shared.domain.exception.ForbiddenOperationException;
import com.pausa.api.shared.domain.exception.ResourceNotFoundException;
import com.pausa.api.shared.domain.exception.UnauthorizedException;
import com.pausa.api.shifts.domain.exception.ShiftValidationException;
import com.pausa.api.subscriptions.domain.exception.FeatureNotInPlanException;
import com.pausa.api.subscriptions.domain.exception.PlanLimitReachedException;
import com.pausa.api.subscriptions.domain.exception.SubscriptionSuspendedException;
import com.pausa.api.subscriptions.domain.exception.SubscriptionValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Instant;
import java.util.List;

/**
 * Manejador global de excepciones REST según reglas de backend-java.md.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        List<String> details = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .toList();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiError(Instant.now(), 400, "VALIDATION_ERROR", "Datos de entrada inválidos", details));
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ApiError> handleUnauthorized(UnauthorizedException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ApiError(Instant.now(), 401, ex.getCode(), ex.getMessage(), List.of()));
    }

    @ExceptionHandler(ForbiddenOperationException.class)
    public ResponseEntity<ApiError> handleForbiddenOperation(ForbiddenOperationException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(new ApiError(Instant.now(), 403, ex.getCode(), ex.getMessage(), List.of()));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError(Instant.now(), 404, ex.getCode(), ex.getMessage(), List.of()));
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiError> handleConflict(ConflictException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiError(Instant.now(), 409, ex.getCode(), ex.getMessage(), List.of()));
    }

    @ExceptionHandler(ShiftValidationException.class)
    public ResponseEntity<ApiError> handleShiftValidation(ShiftValidationException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiError(Instant.now(), 400, ex.getCode(), ex.getMessage(), List.of()));
    }

    @ExceptionHandler(SaleValidationException.class)
    public ResponseEntity<ApiError> handleSaleValidation(SaleValidationException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiError(Instant.now(), 400, ex.getCode(), ex.getMessage(), List.of()));
    }

    public record FeatureNotInPlanError(
            Instant timestamp,
            int status,
            String code,
            String message,
            String feature,
            String plan_actual,
            String plan_requerido
    ) {
    }

    public record PlanLimitReachedError(
            Instant timestamp,
            int status,
            String code,
            String message,
            String limit_key,
            long current_value,
            int max_value
    ) {
    }

    public record SubscriptionSuspendedError(
            Instant timestamp,
            int status,
            String code,
            String message,
            Instant fecha_vencimiento
    ) {
    }

    @ExceptionHandler(FeatureNotInPlanException.class)
    public ResponseEntity<FeatureNotInPlanError> handleFeatureNotInPlan(FeatureNotInPlanException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(new FeatureNotInPlanError(
                        Instant.now(),
                        403,
                        ex.getCode(),
                        ex.getMessage(),
                        ex.getFeature(),
                        ex.getPlanActual(),
                        ex.getPlanRequerido()
                ));
    }

    @ExceptionHandler(PlanLimitReachedException.class)
    public ResponseEntity<PlanLimitReachedError> handlePlanLimitReached(PlanLimitReachedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(new PlanLimitReachedError(
                        Instant.now(),
                        403,
                        ex.getCode(),
                        ex.getMessage(),
                        ex.getLimitKey(),
                        ex.getCurrentValue(),
                        ex.getMaxValue()
                ));
    }

    @ExceptionHandler(SubscriptionSuspendedException.class)
    public ResponseEntity<SubscriptionSuspendedError> handleSubscriptionSuspended(SubscriptionSuspendedException ex) {
        return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED)
                .body(new SubscriptionSuspendedError(
                        Instant.now(),
                        402,
                        ex.getCode(),
                        ex.getMessage(),
                        ex.getFechaVencimiento()
                ));
    }

    @ExceptionHandler(SubscriptionValidationException.class)
    public ResponseEntity<ApiError> handleSubscriptionValidation(SubscriptionValidationException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiError(Instant.now(), 400, ex.getCode(), ex.getMessage(), List.of()));
    }

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ApiError> handleDomain(DomainException ex) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(new ApiError(Instant.now(), 422, ex.getCode(), ex.getMessage(), List.of()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(new ApiError(Instant.now(), 403, "ACCESS_DENIED", ex.getMessage(), List.of()));
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ApiError> handleOptimisticLock(OptimisticLockingFailureException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiError(
                        Instant.now(),
                        409,
                        "CONCURRENT_MODIFICATION",
                        "El registro fue modificado por otro usuario. Recargá e intentá nuevamente.",
                        List.of()
                ));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("Violación de integridad de datos: {}", ex.getMostSpecificCause().getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiError(
                        Instant.now(),
                        409,
                        "DATA_INTEGRITY_ERROR",
                        "Operación en conflicto con una restricción de integridad de datos.",
                        List.of()
                ));
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class,
            MultipartException.class,
            MissingServletRequestPartException.class,
            IllegalArgumentException.class
    })
    public ResponseEntity<ApiError> handleBadRequest(Exception ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiError(
                        Instant.now(),
                        400,
                        "BAD_REQUEST",
                        "Solicitud inválida o formato de datos incorrecto.",
                        List.of(ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName())
                ));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNoResourceFound(NoResourceFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError(
                        Instant.now(),
                        404,
                        "ENDPOINT_NOT_FOUND",
                        "El recurso o endpoint solicitado no existe.",
                        List.of(ex.getResourcePath())
                ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex) {
        log.error("Error interno no controlado", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError(
                        Instant.now(),
                        500,
                        "INTERNAL_ERROR",
                        "Ocurrió un error interno al procesar la operación.",
                        List.of()
                ));
    }
}
