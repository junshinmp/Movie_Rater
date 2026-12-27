package com.movieratings.userservice;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.*;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import com.movieratings.userservice.model.UserServiceDtos.*;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
// This context test has no mocks and needs no Mockito agent or mock-reset listeners.
@TestExecutionListeners(DependencyInjectionTestExecutionListener.class)
class UserApplicationTest {
    @TempDir static Path directory;
    @Autowired IUser users;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("users.storage.file", () -> directory.resolve("users.json").toString());
        registry.add("users.settings.storage.file", () -> directory.resolve("preferences/settings.json").toString());
        registry.add("users.session-ttl", () -> "30m");
    }

    @Test
    void applicationWiresAccountsWithoutExternalServices() {
        var account = users.createUser(new CreateUserRequest("context-user", "a long test password"));
        var session = users.login(new LoginRequest("context-user", "a long test password"));
        assertThat(users.getCurrentUser(session.accessToken())).isEqualTo(account);
        users.updateSettings(session.accessToken(), new UpdateUserSettingsRequest("dark", "Asia/Seoul"));
        assertThat(users.getSettings(session.accessToken()).timezone()).isEqualTo("Asia/Seoul");
        assertThat(directory.resolve("preferences/settings.json")).exists();
    }
}
