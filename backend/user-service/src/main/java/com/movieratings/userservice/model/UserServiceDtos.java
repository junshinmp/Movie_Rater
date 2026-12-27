package com.movieratings.userservice.model;

/** Request and response DTOs for user-service. */
public final class UserServiceDtos {
    private UserServiceDtos() {}

    public record ChangePasswordRequest(String currentPassword, String newPassword) {
        @Override
        public String toString() { return "ChangePasswordRequest[REDACTED]"; }
    }

    public record CreateUserRequest(String username, String password) {
        @Override
        public String toString() { return "CreateUserRequest[REDACTED]"; }
    }

    public record DeleteUserRequest(String password) {
        @Override
        public String toString() { return "DeleteUserRequest[REDACTED]"; }
    }

    public record LoginRequest(String username, String password) {
        @Override
        public String toString() { return "LoginRequest[REDACTED]"; }
    }

    public record LoginResponse(String accessToken, String tokenType, java.time.Instant expiresAt, UserResponse user) {
        @Override
        public String toString() { return "LoginResponse[REDACTED]"; }
    }

    public record UserResponse(String userId, String username, java.time.Instant createdAt) {}

    /** Omitted or null fields retain their current values; at least one field is required. */
    public record UpdateUserSettingsRequest(String theme, String timezone) {}

    public record UserSettingsResponse(String userId, String theme, String timezone) {}
}
