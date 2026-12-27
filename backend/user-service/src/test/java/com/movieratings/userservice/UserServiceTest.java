package com.movieratings.userservice;

import java.nio.file.*;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import com.movieratings.userservice.model.UserServiceDtos.*;
import com.movieratings.userservice.service.*;
import static org.assertj.core.api.Assertions.*;

class UserServiceTest {
    @TempDir Path directory;
    private Path file;
    private UserService users;
    private final MutableClock clock = new MutableClock();
    private static final String PASSWORD = "a long test password";

    @BeforeEach
    void setUp() {
        file = directory.resolve("users.json");
        users = new UserService(file.toString(), Duration.ofHours(1), clock);
    }

    @Test
    void accountsPersistWithSaltedHashesButSessionsDoNot() throws Exception {
        var alice = users.createUser(new CreateUserRequest(" Alice ", PASSWORD));
        var bob = users.createUser(new CreateUserRequest("bob", PASSWORD));
        var login = login("ALICE");
        assertThat(login.user()).isEqualTo(alice);
        assertThat(alice.username()).isEqualTo("alice");
        assertThat(bob.userId()).isNotEqualTo(alice.userId());
        assertThat(login.accessToken()).hasSize(43);
        assertThat(login.expiresAt()).isEqualTo(clock.instant().plusSeconds(3600));
        assertThat(users.getCurrentUser(login.accessToken())).isEqualTo(alice);
        String content = Files.readString(file);
        assertThat(content).doesNotContain(PASSWORD, login.accessToken());
        var json = tools.jackson.databind.json.JsonMapper.builder().build().readTree(content);
        assertThat(json.get(0).get("passwordHash").asString())
                .isNotEqualTo(json.get(1).get("passwordHash").asString());
        UserService restarted = new UserService(file.toString(), Duration.ofHours(1), clock);
        assertThat(restarted.login(new LoginRequest("alice", PASSWORD)).user()).isEqualTo(alice);
        assertUnauthorized(() -> restarted.getCurrentUser(login.accessToken()));
        if (Files.getFileStore(file).supportsFileAttributeView("posix")) {
            assertThat(Files.getPosixFilePermissions(file)).isEqualTo(
                    java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"));
        }
    }

    @Test
    void duplicateNamesAndInvalidCredentials() {
        users.createUser(new CreateUserRequest("alice", PASSWORD));
        assertThatThrownBy(() -> users.createUser(new CreateUserRequest(" ALICE ", PASSWORD)))
                .isInstanceOfSatisfying(UserException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.CONFLICT));
        assertUnauthorized(() -> users.login(new LoginRequest("alice", "wrong")));
        assertUnauthorized(() -> users.login(new LoginRequest("unknown", PASSWORD)));
    }

    @Test
    void logoutOnlyRevokesItsSessionAndIsIdempotent() {
        users.createUser(new CreateUserRequest("alice", PASSWORD));
        String first = login("alice").accessToken();
        String second = login("alice").accessToken();
        assertThat(first).isNotEqualTo(second);
        users.logout(first);
        users.logout(first);
        assertUnauthorized(() -> users.getCurrentUser(first));
        assertThat(users.getCurrentUser(second).username()).isEqualTo("alice");
    }

    @Test
    void sessionsExpireAtTheirDeadlineWithoutSleeping() {
        users.createUser(new CreateUserRequest("alice", PASSWORD));
        String token = login("alice").accessToken();
        clock.now = clock.now.plusSeconds(3599);
        assertThat(users.getCurrentUser(token).username()).isEqualTo("alice");
        clock.now = clock.now.plusSeconds(1);
        assertUnauthorized(() -> users.getCurrentUser(token));
        assertUnauthorized(() -> users.getSettings(token));
        assertUnauthorized(() -> users.updateSettings(token, new UpdateUserSettingsRequest("dark", null)));
        assertUnauthorized(() -> users.resetSettings(token));
    }

    @Test
    void passwordChangeAndDeletionRequirePasswordAndRevokeEverySession() {
        users.createUser(new CreateUserRequest("alice", PASSWORD));
        users.createUser(new CreateUserRequest("bob", PASSWORD));
        String bob = login("bob").accessToken();
        String first = login("alice").accessToken();
        String second = login("alice").accessToken();
        assertUnauthorized(() -> users.changePassword(first, new ChangePasswordRequest("wrong", "a new long password")));
        assertThat(users.getCurrentUser(first).username()).isEqualTo("alice");
        users.changePassword(first, new ChangePasswordRequest(PASSWORD, "a new long password"));
        assertUnauthorized(() -> users.getCurrentUser(first));
        assertUnauthorized(() -> users.getCurrentUser(second));
        assertUnauthorized(() -> login("alice"));
        String fresh = users.login(new LoginRequest("alice", "a new long password")).accessToken();
        String another = users.login(new LoginRequest("alice", "a new long password")).accessToken();
        assertUnauthorized(() -> users.deleteUser(fresh, new DeleteUserRequest("wrong")));
        users.deleteUser(fresh, new DeleteUserRequest("a new long password"));
        assertUnauthorized(() -> users.getCurrentUser(fresh));
        assertUnauthorized(() -> users.getCurrentUser(another));
        assertUnauthorized(() -> users.login(new LoginRequest("alice", "a new long password")));
        assertThat(users.getCurrentUser(bob).username()).isEqualTo("bob");
        users.createUser(new CreateUserRequest("alice", PASSWORD));
        assertUnauthorized(() -> users.getCurrentUser(fresh));
    }

    @Test
    void corruptOrInaccessibleStorageIsNeverReset() throws Exception {
        users.createUser(new CreateUserRequest("alice", PASSWORD));
        String token = login("alice").accessToken();
        String original = Files.readString(file);
        for (String content : List.of("broken", "null", "{}", "[null]", "[{}]",
                "[" + original.substring(1, original.length() - 1) + "," + original.substring(1))) {
            Files.writeString(file, content);
            assertThatThrownBy(() -> users.createUser(new CreateUserRequest("bob", PASSWORD)))
                    .isInstanceOf(UserStorageException.class);
            assertThat(Files.readString(file)).isEqualTo(content);
        }
        Files.delete(file);
        Files.createDirectory(file);
        assertThatThrownBy(() -> users.login(new LoginRequest("alice", PASSWORD))).isInstanceOf(UserStorageException.class);
        Files.delete(file);
        Files.writeString(file, original);
        // A regular file cannot serve as the storage directory.
        Path parentFile = directory.resolve("parent-file");
        Files.writeString(parentFile, "blocked");
        UserService blocked = new UserService(parentFile.resolve("users.json").toString(), Duration.ofHours(1), clock);
        assertThatThrownBy(() -> blocked.createUser(new CreateUserRequest("bob", PASSWORD)))
                .isInstanceOf(UserStorageException.class);
        assertThat(users.getCurrentUser(token).username()).isEqualTo("alice");
    }

    @Test
    void serviceValidatesInputsAndConfiguration() {
        for (String username : List.of("", "aa", "a b", "-alice", "a".repeat(33))) {
            assertThatIllegalArgumentException().isThrownBy(() -> users.createUser(new CreateUserRequest(username, PASSWORD)));
        }
        for (String password : List.of("", "short", " ".repeat(12), "a".repeat(129))) {
            assertThatIllegalArgumentException().isThrownBy(() -> users.createUser(new CreateUserRequest("alice", password)));
        }
        assertThatIllegalArgumentException().isThrownBy(() -> users.createUser(null));
        assertThatIllegalArgumentException().isThrownBy(() -> users.login(new LoginRequest(null, PASSWORD)));
        assertUnauthorized(() -> users.getCurrentUser(null));
        assertUnauthorized(() -> users.logout("bad"));
        for (Duration duration : List.of(Duration.ZERO, Duration.ofSeconds(-1), Duration.ofDays(31))) {
            assertThatIllegalArgumentException().isThrownBy(() -> new UserService(file.toString(), duration, clock));
        }
    }

    private LoginResponse login(String username) { return users.login(new LoginRequest(username, PASSWORD)); }

    private static void assertUnauthorized(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(UserException.class,
                e -> assertThat(e.status()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    private static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
