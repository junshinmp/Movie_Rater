package com.movieratings.userservice;

import com.movieratings.userservice.model.UserServiceDtos.*;

public interface IUser {
    UserResponse createUser(CreateUserRequest request);
    LoginResponse login(LoginRequest request);
    void logout(String token);
    UserResponse getCurrentUser(String token);
    void changePassword(String token, ChangePasswordRequest request);
    void deleteUser(String token, DeleteUserRequest request);
    UserSettingsResponse getSettings(String token);
    UserSettingsResponse updateSettings(String token, UpdateUserSettingsRequest request);
    void resetSettings(String token);
}
