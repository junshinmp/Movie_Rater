package com.movieratings.userservice.controller;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.movieratings.userservice.IUser;
import com.movieratings.userservice.model.UserServiceDtos.*;
import com.movieratings.userservice.service.UserException;

@RestController
@RequestMapping("/users")
public class UserController {
    private final IUser users;

    public UserController(IUser users) { this.users = users; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createUser(@RequestBody CreateUserRequest request) {
        return users.createUser(request);
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest request) { return users.login(request); }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        users.logout(token(authorization));
    }

    @GetMapping("/me")
    public UserResponse currentUser(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return users.getCurrentUser(token(authorization));
    }

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                               @RequestBody ChangePasswordRequest request) {
        users.changePassword(token(authorization), request);
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                           @RequestBody DeleteUserRequest request) {
        users.deleteUser(token(authorization), request);
    }

    private static String token(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new UserException(HttpStatus.UNAUTHORIZED, "A valid bearer token is required");
        }
        return authorization.substring(7);
    }

    @GetMapping("/me/settings")
    public UserSettingsResponse settings(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return users.getSettings(token(authorization));
    }

    @PatchMapping("/me/settings")
    public UserSettingsResponse updateSettings(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                               @RequestBody UpdateUserSettingsRequest request) {
        return users.updateSettings(token(authorization), request);
    }

    @DeleteMapping("/me/settings")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetSettings(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        users.resetSettings(token(authorization));
    }
}
