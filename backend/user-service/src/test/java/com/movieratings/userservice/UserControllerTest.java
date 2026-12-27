package com.movieratings.userservice;

import java.nio.file.*;
import java.time.Duration;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import com.movieratings.userservice.controller.*;
import com.movieratings.userservice.service.UserService;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.assertThat;

class UserControllerTest {
    @TempDir Path directory;
    private MockMvc mvc;
    private static final String CREDENTIALS = "{\"username\":\"alice\",\"password\":\"a long test password\"}";

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new UserController(
                new UserService(directory.resolve("users.json").toString(), Duration.ofHours(1))))
                .setControllerAdvice(new UserExceptionHandler()).addFilters(new UserResponseHeaders()).build();
    }

    @Test
    void accountLifecycleAndSafeResponses() throws Exception {
        var created = mvc.perform(post("/users").contentType(MediaType.APPLICATION_JSON).content(CREDENTIALS))
                .andExpect(status().isCreated()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.userId").isNotEmpty()).andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.username").value("alice")).andReturn();
        assertThat(created.getResponse().getContentAsString()).doesNotContain("password", "Hash");
        mvc.perform(post("/users").contentType(MediaType.APPLICATION_JSON).content(CREDENTIALS))
                .andExpect(status().isConflict());
        String token = login(CREDENTIALS);
        mvc.perform(get("/users/me").header("Authorization", "bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("alice"));
        mvc.perform(post("/users/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(post("/users/logout").header("Authorization", "Bearer " + token)).andExpect(status().isNoContent());
        mvc.perform(get("/users/me").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
        token = login(CREDENTIALS);
        mvc.perform(put("/users/me/password").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"a long test password\",\"newPassword\":\"a new long password\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/users/me").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
        token = login("{\"username\":\"alice\",\"password\":\"a new long password\"}");
        mvc.perform(delete("/users/me").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/users/me").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"a new long password\"}"))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get("/users/me").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "null", "{", "[]", "{\"username\":\"alice\"}",
            "{\"username\":null,\"password\":\"a long test password\"}",
            "{\"username\":\"alice\",\"password\":\"short\"}",
            "{\"username\":\"a b\",\"password\":\"a long test password\"}"})
    void invalidRegistrationReturnsSanitizedBadRequest(String body) throws Exception {
        var result = mvc.perform(post("/users").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(header().string("Cache-Control", "no-store")).andReturn();
        assertThat(result.getResponse().getContentAsString()).doesNotContain("a long test password");
        assertThat(Files.exists(directory.resolve("users.json"))).isFalse();
    }

    @Test
    void invalidHeadersAndCredentialsReturnUnauthorized() throws Exception {
        mvc.perform(get("/users/me")).andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        for (String header : new String[]{"Basic abc", "Bearer ", "Bearer bad", "Bearer " + "a".repeat(43)}) {
            mvc.perform(get("/users/me").header("Authorization", header)).andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/users/login").contentType(MediaType.APPLICATION_JSON).content(CREDENTIALS))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.detail").value("Invalid username or password"));
        mvc.perform(post("/users/logout")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/users/me").contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void corruptedStorageReturnsSanitizedServerError() throws Exception {
        Files.writeString(directory.resolve("users.json"), "broken");
        mvc.perform(post("/users/login").contentType(MediaType.APPLICATION_JSON).content(CREDENTIALS))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("User storage is unavailable"));
    }

    private String login(String body) throws Exception {
        var result = mvc.perform(post("/users/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.tokenType").value("Bearer")).andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist()).andReturn();
        return tools.jackson.databind.json.JsonMapper.builder().build()
                .readTree(result.getResponse().getContentAsString()).get("accessToken").asString();
    }

    @Test
    void settingsCanBeReadUpdatedAndResetWithValidation() throws Exception {
        mvc.perform(post("/users").contentType(MediaType.APPLICATION_JSON).content(CREDENTIALS))
                .andExpect(status().isCreated());
        String authorization = "Bearer " + login(CREDENTIALS);
        mvc.perform(get("/users/me/settings").header("Authorization", authorization))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.userId").isNotEmpty()).andExpect(jsonPath("$.theme").value("system"))
                .andExpect(jsonPath("$.timezone").value("UTC"));
        mvc.perform(patch("/users/me/settings").header("Authorization", authorization)
                .contentType(MediaType.APPLICATION_JSON).content("{\"theme\":\"dark\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.theme").value("dark"))
                .andExpect(jsonPath("$.timezone").value("UTC"));
        mvc.perform(patch("/users/me/settings").header("Authorization", authorization)
                .contentType(MediaType.APPLICATION_JSON).content("{\"timezone\":\"America/New_York\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.theme").value("dark"))
                .andExpect(jsonPath("$.timezone").value("America/New_York"));
        for (String invalid : new String[]{"{}", "null", "{", "[]", "{\"theme\":\"blue\"}",
                "{\"theme\":\"\"}", "{\"timezone\":\"\"}", "{\"timezone\":\"Mars/Olympus\"}",
                "{\"theme\":null,\"timezone\":null}", "{\"theme\":{}}"}) {
            mvc.perform(patch("/users/me/settings").header("Authorization", authorization)
                    .contentType(MediaType.APPLICATION_JSON).content(invalid)).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/users/me/settings").header("Authorization", authorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.theme").value("dark"))
                .andExpect(jsonPath("$.timezone").value("America/New_York"));
        mvc.perform(delete("/users/me/settings").header("Authorization", authorization))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get("/users/me/settings").header("Authorization", authorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.theme").value("system"))
                .andExpect(jsonPath("$.timezone").value("UTC"));
    }

    @Test
    void settingsRequireAuthenticationAndStorageFailuresAreSanitized() throws Exception {
        mvc.perform(get("/users/me/settings")).andExpect(status().isUnauthorized());
        mvc.perform(patch("/users/me/settings").contentType(MediaType.APPLICATION_JSON).content("{\"theme\":\"dark\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/users/me/settings")).andExpect(status().isUnauthorized());
        mvc.perform(post("/users").contentType(MediaType.APPLICATION_JSON).content(CREDENTIALS))
                .andExpect(status().isCreated());
        String authorization = "Bearer " + login(CREDENTIALS);
        Files.writeString(directory.resolve("user-settings.json"), "broken");
        mvc.perform(get("/users/me/settings").header("Authorization", authorization))
                .andExpect(status().isInternalServerError()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.detail").value("User storage is unavailable"));
        mvc.perform(patch("/users/me/settings").header("Authorization", authorization)
                .contentType(MediaType.APPLICATION_JSON).content("{\"theme\":\"dark\"}"))
                .andExpect(status().isInternalServerError()).andExpect(jsonPath("$.detail").value("User storage is unavailable"));
    }
}
