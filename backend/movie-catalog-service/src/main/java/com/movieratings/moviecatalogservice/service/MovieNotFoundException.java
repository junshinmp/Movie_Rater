package com.movieratings.moviecatalogservice.service;

public class MovieNotFoundException extends RuntimeException {
    public MovieNotFoundException() { super("Movie not found"); }
}
