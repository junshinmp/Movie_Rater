package com.movieratings.moviecatalogservice.controller;

import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.movieratings.moviecatalogservice.service.MovieNotFoundException;
import com.movieratings.moviecatalogservice.service.MovieProviderException;

@RestControllerAdvice
public class MovieCatalogExceptionHandler {
    @ExceptionHandler(MovieNotFoundException.class)
    public ProblemDetail notFound() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Movie not found");
    }

    @ExceptionHandler(MovieProviderException.class)
    public ProblemDetail providerFailure() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "Movie provider is unavailable");
    }

    @ExceptionHandler(DataAccessException.class)
    public ProblemDetail cacheFailure() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "Search history storage is unavailable");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail invalidArgument(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }
}
