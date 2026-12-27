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

class UserSettingsTest {
    @TempDir Path directory;
    private UserService users;
    private Path accountsFile;
    private Path settingsFile;
    private String aliceToken;
    private String aliceId;
    private static final String PASSWORD = "a long test password";

    @BeforeEach
    void setUp() {
        accountsFile = directory.resolve("accounts/users.json");
        settingsFile = directory.resolve("preferences/settings.json");
        users = service();
        aliceId = users.createUser(new CreateUserRequest("alice", PASSWORD)).userId();
        aliceToken = users.login(new LoginRequest("alice", PASSWORD)).accessToken();
    }

    @Test
    void defaultsDoNotRequireOrCreateSettingsFile() {
        assertThat(users.getSettings(aliceToken)).isEqualTo(new UserSettingsResponse(aliceId, "system", "UTC"));
        users.resetSettings(aliceToken);
        assertThat(settingsFile).doesNotExist();
    }

    @Test
    void partialUpdatesPersistSeparatelyAndSurviveRestartAndPasswordChanges() throws Exception {
        String accounts = Files.readString(accountsFile);
        users.updateSettings(aliceToken, new UpdateUserSettingsRequest("dark", null));
        assertThat(users.updateSettings(aliceToken, new UpdateUserSettingsRequest(null, "America/New_York")))
                .isEqualTo(new UserSettingsResponse(aliceId, "dark", "America/New_York"));
        assertThat(Files.readString(accountsFile)).isEqualTo(accounts);
        assertThat(Files.readString(settingsFile)).contains(aliceId, "dark", "America/New_York")
                .doesNotContain(PASSWORD, aliceToken, "passwordHash");
        UserService restarted = service();
        String fresh = restarted.login(new LoginRequest("alice", PASSWORD)).accessToken();
        assertThat(restarted.getSettings(fresh)).isEqualTo(users.getSettings(aliceToken));
        restarted.changePassword(fresh, new ChangePasswordRequest(PASSWORD, "a new long password"));
        String afterChange = restarted.login(new LoginRequest("alice", "a new long password")).accessToken();
        assertThat(restarted.getSettings(afterChange).theme()).isEqualTo("dark");
        if (Files.getFileStore(settingsFile).supportsFileAttributeView("posix")) {
            assertThat(Files.getPosixFilePermissions(settingsFile)).isEqualTo(
                    java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"));
        }
    }

    @Test
    void settingsAreIsolatedAndDeletionRemovesOnlyTheOwnersSettings() throws Exception {
        users.createUser(new CreateUserRequest("bob", PASSWORD));
        String bob = users.login(new LoginRequest("bob", PASSWORD)).accessToken();
        users.updateSettings(aliceToken, new UpdateUserSettingsRequest("dark", "Europe/Paris"));
        assertThat(users.getSettings(bob).theme()).isEqualTo("system");
        var bobSettings = users.updateSettings(bob, new UpdateUserSettingsRequest("light", "Asia/Seoul"));
        assertThat(users.getSettings(aliceToken).theme()).isEqualTo("dark");
        users.resetSettings(aliceToken);
        users.resetSettings(aliceToken);
        assertThat(users.getSettings(aliceToken)).isEqualTo(new UserSettingsResponse(aliceId, "system", "UTC"));
        assertThat(users.getSettings(bob)).isEqualTo(bobSettings);
        users.updateSettings(aliceToken, new UpdateUserSettingsRequest("dark", null));
        users.deleteUser(aliceToken, new DeleteUserRequest(PASSWORD));
        assertThat(Files.readString(settingsFile)).doesNotContain(aliceId);
        assertThat(users.getSettings(bob)).isEqualTo(bobSettings);
        users.createUser(new CreateUserRequest("alice", PASSWORD));
        String replacement = users.login(new LoginRequest("alice", PASSWORD)).accessToken();
        assertThat(users.getSettings(replacement).theme()).isEqualTo("system");
    }

    @Test
    void invalidUpdatesDoNotModifySavedSettings() throws Exception {
        users.updateSettings(aliceToken, new UpdateUserSettingsRequest("dark", "Europe/Paris"));
        String original = Files.readString(settingsFile);
        for (var request : List.of(new UpdateUserSettingsRequest(null, null),
                new UpdateUserSettingsRequest("blue", null), new UpdateUserSettingsRequest("Dark", null),
                new UpdateUserSettingsRequest("", null), new UpdateUserSettingsRequest("light", "Mars/Olympus"),
                new UpdateUserSettingsRequest(null, ""), new UpdateUserSettingsRequest(null, " "),
                new UpdateUserSettingsRequest(null, "x".repeat(101)))) {
            assertThatIllegalArgumentException().isThrownBy(() -> users.updateSettings(aliceToken, request));
            assertThat(Files.readString(settingsFile)).isEqualTo(original);
        }
        assertThatIllegalArgumentException().isThrownBy(() -> users.updateSettings(aliceToken, null));
        assertThat(users.updateSettings(aliceToken, new UpdateUserSettingsRequest("system", "+05:30")).timezone())
                .isEqualTo("+05:30");
    }

    @Test
    void corruptedSettingsAreNeverResetAndBlockAccountDeletion() throws Exception {
        users.updateSettings(aliceToken, new UpdateUserSettingsRequest("dark", null));
        String original = Files.readString(settingsFile);
        String record = original.substring(1, original.length() - 1);
        for (String content : List.of("broken", "null", "{}", "[null]", "[{}]", "[" + record + "," + record + "]",
                original.replace("dark", "invalid"), original.replace("UTC", "Invalid/Zone"))) {
            Files.writeString(settingsFile, content);
            assertThatThrownBy(() -> users.getSettings(aliceToken)).isInstanceOf(UserStorageException.class);
            assertThatThrownBy(() -> users.updateSettings(aliceToken, new UpdateUserSettingsRequest("light", null)))
                    .isInstanceOf(UserStorageException.class);
            assertThatThrownBy(() -> users.resetSettings(aliceToken)).isInstanceOf(UserStorageException.class);
            assertThatThrownBy(() -> users.deleteUser(aliceToken, new DeleteUserRequest(PASSWORD)))
                    .isInstanceOf(UserStorageException.class);
            assertThat(Files.readString(settingsFile)).isEqualTo(content);
            assertThat(users.getCurrentUser(aliceToken).userId()).isEqualTo(aliceId);
        }
    }

    @Test
    void settingsIoFailuresAreStorageErrors() throws Exception {
        Files.createDirectories(settingsFile);
        assertThatThrownBy(() -> users.getSettings(aliceToken)).isInstanceOf(UserStorageException.class);
        assertThatThrownBy(() -> users.updateSettings(aliceToken, new UpdateUserSettingsRequest("dark", null)))
                .isInstanceOf(UserStorageException.class);
        assertThat(users.getCurrentUser(aliceToken).userId()).isEqualTo(aliceId);
    }

    @Test
    void missingAndRevokedSessionsCannotReadOrChangeSettings() {
        users.logout(aliceToken);
        for (String token : new String[]{null, "bad", aliceToken}) {
            assertUnauthorized(() -> users.getSettings(token));
            assertUnauthorized(() -> users.updateSettings(token, new UpdateUserSettingsRequest("dark", null)));
            assertUnauthorized(() -> users.resetSettings(token));
        }
        assertThat(settingsFile).doesNotExist();
    }

    @Test
    void accountAndSettingsStorageCannotUseTheSamePath() {
        assertThatIllegalArgumentException().isThrownBy(() -> new UserService(accountsFile.toString(),
                accountsFile.getParent().resolve("../accounts/users.json").toString(), Duration.ofHours(1), Clock.systemUTC()));
    }

    private UserService service() {
        return new UserService(accountsFile.toString(), settingsFile.toString(), Duration.ofHours(1), Clock.systemUTC());
    }

    private static void assertUnauthorized(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(UserException.class,
                e -> assertThat(e.status()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }
}
