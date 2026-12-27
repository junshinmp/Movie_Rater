package com.movieratings.movieinfoservice.service;

public class MediaNotFoundException extends RuntimeException {
    public MediaNotFoundException() { super("Media not found"); }
}
