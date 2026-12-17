package com.nourish.web;

import java.util.List;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

/**
 * Turns exceptions into the error answers the phone app expects.
 *
 * @RestControllerAdvice = "when any controller throws one of these, run the matching method here."
 *
 * The app reads only body.detail (nourish-app/src/api.ts). Hand-written errors send a text
 * detail, like FastAPI. Spring's own checks (a missing field, a wrong type) send a list, with
 * status 422 where Spring would say 400. Only the status of those is part of the contract.
 */
@RestControllerAdvice
class ApiExceptionHandler {

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String, Object>> apiException(ApiException e) {
        return ResponseEntity.status(e.status()).body(Map.of("detail", e.getMessage()));
    }

    // The request body failed a check such as @Min / @Max.
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, Object>> invalidBody(MethodArgumentNotValidException e) {
        List<Map<String, Object>> problems = e.getBindingResult().getFieldErrors().stream()
                .map(f -> problem("body." + f.getField(), f.getDefaultMessage(), "value_error"))
                .toList();
        return unprocessable(problems);
    }

    // The body is not valid JSON, or a value has the wrong type.
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, Object>> unreadableBody(HttpMessageNotReadableException e) {
        return unprocessable(List.of(problem("body", "Invalid JSON body", "json_invalid")));
    }

    // A required photo was not sent.
    @ExceptionHandler(MissingServletRequestPartException.class)
    ResponseEntity<Map<String, Object>> missingPart(MissingServletRequestPartException e) {
        return unprocessable(List.of(problem("body." + e.getRequestPartName(), "Field required", "missing")));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ResponseEntity<Map<String, Object>> missingParameter(MissingServletRequestParameterException e) {
        return unprocessable(List.of(problem("query." + e.getParameterName(), "Field required", "missing")));
    }

    // For example ?days=abc or /residents/abc/meals
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<Map<String, Object>> wrongType(MethodArgumentTypeMismatchException e) {
        return unprocessable(List.of(problem(e.getName(), "Input should be a valid " + e.getRequiredType().getSimpleName(), "type_error")));
    }

    // A photo route called with no file upload at all (not even an empty form). Spring says "not a
    // multipart request". FastAPI said the photo fields were required, which is a 422.
    // MaxUploadSizeExceededException is a kind of MultipartException; the more specific handler below wins for it.
    @ExceptionHandler(MultipartException.class)
    ResponseEntity<Map<String, Object>> notMultipart(MultipartException e) {
        return unprocessable(List.of(problem("body", "Field required", "missing")));
    }

    // A photo bigger than the multipart limit. Python reported this as an invalid image.
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String, Object>> tooLarge(MaxUploadSizeExceededException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("detail", "invalid image: image larger than 10 MB"));
    }

    // The database refused a row, for example a supplement id that does not exist (foreign key).
    // Python let this crash with a 500. The request is at fault, so 422 is more honest.
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Map<String, Object>> badReference(DataIntegrityViolationException e) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(Map.of("detail", "a referenced item does not exist, or a value is out of range"));
    }

    private static Map<String, Object> problem(String where, String message, String type) {
        return Map.of("loc", List.of(where.split("\\.")), "msg", String.valueOf(message), "type", type);
    }

    private static ResponseEntity<Map<String, Object>> unprocessable(List<Map<String, Object>> problems) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(Map.of("detail", problems));
    }
}
