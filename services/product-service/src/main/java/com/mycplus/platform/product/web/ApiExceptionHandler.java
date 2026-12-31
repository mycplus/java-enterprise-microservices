package com.mycplus.platform.product.web;

import com.mycplus.platform.product.application.CategoryNotFoundException;
import com.mycplus.platform.product.application.InvalidProductException;
import com.mycplus.platform.product.application.ProductNotFoundException;
import com.mycplus.platform.product.application.ProductStateException;
import com.mycplus.platform.product.application.ProductVersionConflictException;
import com.mycplus.platform.product.application.SkuConflictException;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.MethodParameter;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * One error format for controller, validation, routing and domain failures.
 *
 * <p>Spring MVC's standard exceptions are handled by the base class. Overrides fill in the
 * project's stable {@code code}, {@code correlationId}, {@code instance} and, for validation, an
 * {@code errors} array. Unexpected failures never expose their exception message.
 */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private static final String VALIDATION_DETAIL = "One or more fields are invalid.";
    private static final String INVALID_BODY_DETAIL =
            "The request body is missing, malformed, or has a value of the wrong type.";
    private static final String UNREADABLE_PARAMETERS_DETAIL = "The request parameters could not be read.";
    private static final String INVALID_REQUEST_DETAIL = "The request could not be processed.";
    private static final String ROUTE_DETAIL = "No endpoint matches this path.";
    private static final String METHOD_DETAIL = "The HTTP method is not supported for this path.";
    private static final String MEDIA_TYPE_DETAIL = "The request Content-Type is not supported.";
    private static final String NOT_ACCEPTABLE_DETAIL = "No acceptable response representation is available.";
    private static final String UNEXPECTED_DETAIL = "An unexpected error occurred.";
    private static final String VERSION_CONFLICT_DETAIL =
            "The product changed since it was loaded. Read it again and retry.";

    @ExceptionHandler(ProductNotFoundException.class)
    ResponseEntity<Object> handleProductNotFound(ProductNotFoundException ex, WebRequest request) {
        return respond(ApiErrorCode.PRODUCT_NOT_FOUND, ex.getMessage(), new HttpHeaders(), request, ex);
    }

    @ExceptionHandler(CategoryNotFoundException.class)
    ResponseEntity<Object> handleCategoryNotFound(CategoryNotFoundException ex, WebRequest request) {
        return respond(ApiErrorCode.UNKNOWN_CATEGORY, ex.getMessage(), new HttpHeaders(), request, ex);
    }

    @ExceptionHandler(InvalidProductException.class)
    ResponseEntity<Object> handleInvalidProduct(InvalidProductException ex, WebRequest request) {
        return respond(ApiErrorCode.INVALID_PRODUCT, ex.getMessage(), new HttpHeaders(), request, ex);
    }

    @ExceptionHandler(SkuConflictException.class)
    ResponseEntity<Object> handleSkuConflict(SkuConflictException ex, WebRequest request) {
        return respond(ApiErrorCode.SKU_CONFLICT, ex.getMessage(), new HttpHeaders(), request, ex);
    }

    @ExceptionHandler(ProductStateException.class)
    ResponseEntity<Object> handleProductStateConflict(ProductStateException ex, WebRequest request) {
        return respond(ApiErrorCode.PRODUCT_STATE_CONFLICT, ex.getMessage(), new HttpHeaders(), request, ex);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<Object> handleVersionConflict(OptimisticLockingFailureException ex, WebRequest request) {
        return respond(
                ApiErrorCode.PRODUCT_VERSION_CONFLICT,
                VERSION_CONFLICT_DETAIL,
                new HttpHeaders(),
                request,
                ex);
    }

    @ExceptionHandler(ProductVersionConflictException.class)
    ResponseEntity<Object> handleProductVersionConflict(ProductVersionConflictException ex, WebRequest request) {
        return respond(
                ApiErrorCode.PRODUCT_VERSION_CONFLICT,
                VERSION_CONFLICT_DETAIL,
                new HttpHeaders(),
                request,
                ex);
    }

    @ExceptionHandler(InvalidRequestException.class)
    ResponseEntity<Object> handleInvalidRequest(InvalidRequestException ex, WebRequest request) {
        return respond(ApiErrorCode.INVALID_REQUEST, ex.getMessage(), new HttpHeaders(), request, ex);
    }

    /**
     * Tomcat reads the parameters when a controller first asks for one, so a badly encoded value such
     * as {@code ?search=%zz} arrives here as an exception and would otherwise count as a server error.
     */
    @ExceptionHandler(InvalidParameterException.class)
    ResponseEntity<Object> handleUnreadableParameters(InvalidParameterException ex, WebRequest request) {
        HttpStatusCode status = HttpStatusCode.valueOf(ex.getErrorCode());
        ApiErrorCode code = status.isSameCodeAs(HttpStatus.BAD_REQUEST)
                ? ApiErrorCode.INVALID_REQUEST
                : ApiErrorCode.REQUEST_REJECTED;
        return respond(code, status, UNREADABLE_PARAMETERS_DETAIL, new HttpHeaders(), request, ex);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException ex, WebRequest request) {
        List<FieldViolation> errors = new ArrayList<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            errors.add(new FieldViolation(fieldName(violation), messageOf(violation.getMessage())));
        }
        ProblemDetail problem = problem(
                ApiErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST, VALIDATION_DETAIL, request);
        problem.setProperty("errors", normalize(errors));
        return finish(
                ApiErrorCode.VALIDATION_FAILED,
                HttpStatus.BAD_REQUEST,
                problem,
                new HttpHeaders(),
                request,
                ex);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        return respond(ApiErrorCode.INTERNAL_ERROR, UNEXPECTED_DETAIL, new HttpHeaders(), request, ex);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldViolation> errors = new ArrayList<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.add(new FieldViolation(error.getField(), messageOf(error.getDefaultMessage())));
        }
        for (ObjectError error : ex.getBindingResult().getGlobalErrors()) {
            errors.add(new FieldViolation("_global", messageOf(error.getDefaultMessage())));
        }
        ProblemDetail problem = problem(ApiErrorCode.VALIDATION_FAILED, status, VALIDATION_DETAIL, request);
        problem.setProperty("errors", normalize(errors));
        return finish(ApiErrorCode.VALIDATION_FAILED, status, problem, headers, request, ex);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return respond(ApiErrorCode.INVALID_REQUEST, status, INVALID_BODY_DETAIL, headers, request, ex);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            return respond(ApiErrorCode.INTERNAL_ERROR, status, UNEXPECTED_DETAIL, headers, request, ex);
        }
        List<FieldViolation> errors = new ArrayList<>();
        for (ParameterValidationResult result : ex.getParameterValidationResults()) {
            MethodParameter parameter = result.getMethodParameter();
            String field = parameter.getParameterName();
            if (field == null) {
                field = "arg" + parameter.getParameterIndex();
            }
            if (result instanceof ParameterErrors parameterErrors) {
                for (FieldError error : parameterErrors.getFieldErrors()) {
                    errors.add(new FieldViolation(
                            field + "." + error.getField(), messageOf(error.getDefaultMessage())));
                }
                for (ObjectError error : parameterErrors.getGlobalErrors()) {
                    errors.add(new FieldViolation(field, messageOf(error.getDefaultMessage())));
                }
            }
            else {
                for (MessageSourceResolvable error : result.getResolvableErrors()) {
                    errors.add(new FieldViolation(field, messageOf(error)));
                }
            }
        }
        for (MessageSourceResolvable error : ex.getCrossParameterValidationResults()) {
            errors.add(new FieldViolation("_global", messageOf(error)));
        }
        ProblemDetail problem = problem(ApiErrorCode.VALIDATION_FAILED, status, VALIDATION_DETAIL, request);
        problem.setProperty("errors", normalize(errors));
        return finish(ApiErrorCode.VALIDATION_FAILED, status, problem, headers, request, ex);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String field = ex.getPropertyName();
        String detail = field == null
                ? "A request parameter has an invalid value."
                : "Parameter '" + field + "' has an invalid value.";
        return respond(ApiErrorCode.INVALID_REQUEST, status, detail, headers, request, ex);
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(
            MissingServletRequestParameterException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return respond(
                ApiErrorCode.INVALID_REQUEST,
                status,
                "Required parameter '" + ex.getParameterName() + "' is missing.",
                headers,
                request,
                ex);
    }

    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(
            NoResourceFoundException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return respond(ApiErrorCode.ROUTE_NOT_FOUND, status, ROUTE_DETAIL, headers, request, ex);
    }

    @Override
    protected ResponseEntity<Object> handleNoHandlerFoundException(
            NoHandlerFoundException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return respond(ApiErrorCode.ROUTE_NOT_FOUND, status, ROUTE_DETAIL, headers, request, ex);
    }

    @Override
    protected ResponseEntity<Object> handleHttpRequestMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return respond(ApiErrorCode.METHOD_NOT_ALLOWED, status, METHOD_DETAIL, headers, request, ex);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMediaTypeNotSupported(
            HttpMediaTypeNotSupportedException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return respond(
                ApiErrorCode.UNSUPPORTED_MEDIA_TYPE, status, MEDIA_TYPE_DETAIL, headers, request, ex);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMediaTypeNotAcceptable(
            HttpMediaTypeNotAcceptableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return respond(ApiErrorCode.NOT_ACCEPTABLE, status, NOT_ACCEPTABLE_DETAIL, headers, request, ex);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            return respond(ApiErrorCode.INTERNAL_ERROR, status, UNEXPECTED_DETAIL, headers, request, ex);
        }
        return switch (status.value()) {
            case 400 -> respond(ApiErrorCode.INVALID_REQUEST, status, INVALID_REQUEST_DETAIL, headers, request, ex);
            case 404 -> respond(ApiErrorCode.ROUTE_NOT_FOUND, status, ROUTE_DETAIL, headers, request, ex);
            case 405 -> respond(ApiErrorCode.METHOD_NOT_ALLOWED, status, METHOD_DETAIL, headers, request, ex);
            case 406 -> respond(ApiErrorCode.NOT_ACCEPTABLE, status, NOT_ACCEPTABLE_DETAIL, headers, request, ex);
            case 415 -> respond(
                    ApiErrorCode.UNSUPPORTED_MEDIA_TYPE, status, MEDIA_TYPE_DETAIL, headers, request, ex);
            default -> respond(
                    ApiErrorCode.REQUEST_REJECTED, status, INVALID_REQUEST_DETAIL, headers, request, ex);
        };
    }

    private ResponseEntity<Object> respond(
            ApiErrorCode code, String detail, HttpHeaders headers, WebRequest request, Exception ex) {
        if (code.status() == null) {
            throw new IllegalArgumentException("status is required for " + code);
        }
        return respond(code, code.status(), detail, headers, request, ex);
    }

    private ResponseEntity<Object> respond(
            ApiErrorCode code,
            HttpStatusCode status,
            String detail,
            HttpHeaders headers,
            WebRequest request,
            Exception ex) {
        return finish(code, status, problem(code, status, detail, request), headers, request, ex);
    }

    private ResponseEntity<Object> finish(
            ApiErrorCode code,
            HttpStatusCode status,
            ProblemDetail problem,
            HttpHeaders headers,
            WebRequest request,
            Exception ex) {
        writeLog(code, status, request, ex);
        HttpHeaders responseHeaders = new HttpHeaders();
        if (headers != null) {
            responseHeaders.putAll(headers);
        }
        responseHeaders.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return ResponseEntity.status(status).headers(responseHeaders).body(problem);
    }

    private static ProblemDetail problem(
            ApiErrorCode code, HttpStatusCode status, String detail, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(code.type());
        problem.setTitle(code.title());
        problem.setInstance(instance(request));
        problem.setProperty("code", code.code());
        problem.setProperty("correlationId", correlationId(request));
        return problem;
    }

    private static URI instance(WebRequest request) {
        if (request instanceof ServletWebRequest servletRequest) {
            try {
                return URI.create(servletRequest.getRequest().getRequestURI());
            }
            catch (IllegalArgumentException ex) {
                return URI.create("/");
            }
        }
        return URI.create("/");
    }

    private static String correlationId(WebRequest request) {
        Object attribute = request.getAttribute(CorrelationIdFilter.ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        if (attribute instanceof String correlationId) {
            return correlationId;
        }
        if (request instanceof ServletWebRequest servletRequest) {
            HttpServletResponse response = servletRequest.getResponse();
            if (response != null) {
                String existing = response.getHeader(CorrelationIdFilter.HEADER);
                if (existing != null) {
                    return existing;
                }
                String generated = UUID.randomUUID().toString();
                response.setHeader(CorrelationIdFilter.HEADER, generated);
                return generated;
            }
        }
        return UUID.randomUUID().toString();
    }

    private static List<FieldViolation> normalize(List<FieldViolation> errors) {
        return errors.stream()
                .distinct()
                .sorted(Comparator.comparing(FieldViolation::field).thenComparing(FieldViolation::message))
                .toList();
    }

    private static String messageOf(String message) {
        return message == null || message.isBlank() ? "is invalid" : message;
    }

    private static String messageOf(MessageSourceResolvable error) {
        return messageOf(error.getDefaultMessage());
    }

    private static String fieldName(ConstraintViolation<?> violation) {
        String path = violation.getPropertyPath().toString();
        int separator = path.indexOf('.');
        String field = separator >= 0 ? path.substring(separator + 1) : path;
        return field.isBlank() ? "_global" : field;
    }

    private static void writeLog(ApiErrorCode code, HttpStatusCode status, WebRequest request, Exception ex) {
        LoggingEventBuilder event = log.atLevel(code.logLevel());
        if (status.is5xxServerError()) {
            event = event.setCause(ex);
        }
        event.log("API error code={} status={} path={} correlationId={}",
                code.code(), status.value(), instance(request).getPath(), correlationId(request));
    }
}
