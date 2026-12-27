package com.movieratings.movieinfoservice.controller;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.movieratings.movieinfoservice.service.*;

@RestControllerAdvice
public class MovieInfoExceptionHandler {
    @ExceptionHandler(MediaNotFoundException.class)
    public ProblemDetail notFound() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Media not found");
    }

    @ExceptionHandler(TmdbUnavailableException.class)
    public ProblemDetail unavailable() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "Movie metadata provider is unavailable");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail invalid(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }
}
