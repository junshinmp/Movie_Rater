package com.movieratings.userservice.service;

public class UserStorageException extends RuntimeException {
    public UserStorageException(Throwable cause) { super("User storage is unavailable", cause); }
}
