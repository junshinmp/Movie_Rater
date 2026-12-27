package com.movieratings.userservice.service;

import java.security.SecureRandom;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.stereotype.Service;
import com.movieratings.userservice.IUser;
import com.movieratings.userservice.model.UserServiceDtos.*;

/** File-backed accounts and process-local, revocable sessions. */
@Service
public class UserService implements IUser {
    private final UserStore store;
    private final Duration sessionTtl;
    private final Clock clock;
    private final PasswordEncoder passwords = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash = passwords.encode(UUID.randomUUID().toString());
    private final Map<String, Session> sessions = new HashMap<>();

    @Autowired
    public UserService(@Value("${users.storage.file:data/users.json}") String filename,
                       @Value("${users.session-ttl:12h}") Duration sessionTtl) {
        this(filename, sessionTtl, Clock.systemUTC());
    }

    public UserService(String filename, Duration sessionTtl, Clock clock) {
        if (sessionTtl == null || sessionTtl.isNegative() || sessionTtl.isZero()
                || sessionTtl.compareTo(Duration.ofDays(30)) > 0) {
            throw new IllegalArgumentException("users.session-ttl must be positive and at most 30 days");
        }
        this.store = new UserStore(filename);
        this.sessionTtl = sessionTtl;
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public synchronized UserResponse createUser(CreateUserRequest request) {
        requireRequest(request);
        String username = normalizeUsername(request.username());
        validateNewPassword(request.password());
        List<StoredUser> users = store.read();
        if (users.stream().anyMatch(user -> user.username().equals(username))) {
            throw new UserException(HttpStatus.CONFLICT, "Username is already registered");
        }
        StoredUser user = new StoredUser(UUID.randomUUID().toString(), username,
                passwords.encode(request.password()), clock.instant());
        users.add(user);
        store.write(users);
        return user.response();
    }

    @Override
    public synchronized LoginResponse login(LoginRequest request) {
        requireRequest(request);
        String username = normalizeUsername(request.username());
        validatePasswordInput(request.password());
        StoredUser user = store.read().stream().filter(candidate -> candidate.username().equals(username))
                .findFirst().orElse(null);
        // An unknown account still performs the password derivation.
        boolean matches = passwords.matches(request.password(), user == null ? dummyHash : user.passwordHash());
        if (!matches || user == null) throw unauthorized("Invalid username or password");
        purgeExpiredSessions();
        byte[] bytes = new byte[32];
        String token;
        do {
            random.nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        } while (sessions.containsKey(token));
        Instant expiresAt = clock.instant().plus(sessionTtl);
        sessions.put(token, new Session(user.userId(), expiresAt));
        return new LoginResponse(token, "Bearer", expiresAt, user.response());
    }

    @Override
    public synchronized UserResponse getCurrentUser(String token) {
        return authenticatedUser(token, store.read()).response();
    }

    @Override
    public synchronized void logout(String token) {
        validateToken(token);
        purgeExpiredSessions();
        // Idempotent for a well-formed token, including a previously revoked session.
        sessions.remove(token);
    }

    @Override
    public synchronized void changePassword(String token, ChangePasswordRequest request) {
        requireRequest(request);
        List<StoredUser> users = store.read();
        StoredUser user = authenticatedUser(token, users);
        verifyPassword(request.currentPassword(), user);
        validateNewPassword(request.newPassword());
        users.set(users.indexOf(user), new StoredUser(user.userId(), user.username(),
                passwords.encode(request.newPassword()), user.createdAt()));
        store.write(users);
        revokeSessions(user.userId());
    }

    @Override
    public synchronized void deleteUser(String token, DeleteUserRequest request) {
        requireRequest(request);
        List<StoredUser> users = store.read();
        StoredUser user = authenticatedUser(token, users);
        verifyPassword(request.password(), user);
        users.remove(user);
        store.write(users);
        revokeSessions(user.userId());
    }

    private StoredUser authenticatedUser(String token, List<StoredUser> users) {
        validateToken(token);
        purgeExpiredSessions();
        Session session = sessions.get(token);
        if (session == null) throw unauthorized("Invalid or expired session");
        for (StoredUser user : users) {
            if (user.userId().equals(session.userId())) return user;
        }
        revokeSessions(session.userId());
        throw unauthorized("Invalid or expired session");
    }

    private void verifyPassword(String password, StoredUser user) {
        validatePasswordInput(password);
        if (!passwords.matches(password, user.passwordHash())) throw unauthorized("Invalid password");
    }

    private void revokeSessions(String userId) {
        sessions.values().removeIf(session -> session.userId().equals(userId));
    }

    private void purgeExpiredSessions() {
        Instant now = clock.instant();
        sessions.values().removeIf(session -> !session.expiresAt().isAfter(now));
    }

    static String normalizeUsername(String username) {
        if (username == null) throw new IllegalArgumentException("username is required");
        String normalized = username.strip().toLowerCase(Locale.ROOT);
        if (!normalized.matches("[a-z0-9_][a-z0-9_.-]{2,31}")) {
            throw new IllegalArgumentException("username must be 3–32 ASCII letters, digits, underscores, dots or hyphens, starting with a letter, digit or underscore");
        }
        return normalized;
    }

    private static void validatePasswordInput(String password) {
        if (password == null || password.isBlank() || password.length() > 128) {
            throw new IllegalArgumentException("password must be nonblank and at most 128 characters");
        }
    }

    private static void validateNewPassword(String password) {
        validatePasswordInput(password);
        if (password.length() < 12) throw new IllegalArgumentException("password must contain at least 12 characters");
    }

    private static void validateToken(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) {
            throw unauthorized("A valid bearer token is required");
        }
    }

    private static void requireRequest(Object request) {
        if (request == null) throw new IllegalArgumentException("Request is required");
    }

    private static UserException unauthorized(String message) {
        return new UserException(HttpStatus.UNAUTHORIZED, message);
    }

    private record Session(String userId, Instant expiresAt) {}
}
