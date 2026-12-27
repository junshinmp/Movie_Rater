package com.movieratings.ratingsservice.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;
import com.movieratings.ratingsservice.service.RatingNotFoundException;

@RestControllerAdvice
public class RatingsExceptionHandler {
    @ExceptionHandler(RatingNotFoundException.class)
    public ProblemDetail notFound(RatingNotFoundException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(com.movieratings.ratingsservice.service.RatingsStorageException.class)
    public ProblemDetail storageFailure() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Ratings storage is unavailable");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail invalidArgument(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }
}
