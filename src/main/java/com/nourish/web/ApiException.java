package com.nourish.web;

import org.springframework.http.HttpStatus;

/**
 * An error the app wants to send back, with a status code and a message.
 * Python did this with HTTPException(404, "resident not found").
 *
 * The phone app shows the "detail" text to staff, so the wording is part of the contract.
 * ApiExceptionHandler turns this into {"detail": "..."}.
 *
 * "extends RuntimeException" means a method can throw it without declaring it.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String detail) {
        super(detail);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }

    public static ApiException notFound(String detail) {
        return new ApiException(HttpStatus.NOT_FOUND, detail);
    }

    /** 422: the request was understood, but the content is not acceptable. FastAPI used this too. */
    public static ApiException unprocessable(String detail) {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, detail);
    }

    public static ApiException badRequest(String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, detail);
    }

    /** 503: something this app depends on, such as the AI, is not available right now. */
    public static ApiException unavailable(String detail) {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, detail);
    }
}
