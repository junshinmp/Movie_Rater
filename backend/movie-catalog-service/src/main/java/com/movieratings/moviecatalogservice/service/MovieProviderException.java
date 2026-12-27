package com.movieratings.moviecatalogservice.service;

public class MovieProviderException extends RuntimeException {
    public MovieProviderException(Throwable cause) { super("Movie provider is unavailable", cause); }
}
