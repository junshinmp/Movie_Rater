package com.movieratings.userservice.service;

import java.time.Instant;
import com.movieratings.userservice.model.UserServiceDtos.UserResponse;

/** Internal persistence type; never returned by the API. */
record StoredUser(String userId, String username, String passwordHash, Instant createdAt) {
    UserResponse response() { return new UserResponse(userId, username, createdAt); }

    @Override
    public String toString() { return "StoredUser[REDACTED]"; }
}
