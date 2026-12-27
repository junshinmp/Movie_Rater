package com.movieratings.movieinfoservice.service;

public class TmdbUnavailableException extends RuntimeException {
    public TmdbUnavailableException(Throwable cause) { super("Movie metadata provider is unavailable", cause); }
}
