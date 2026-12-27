package com.movieratings.userservice.service;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.*;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import com.movieratings.userservice.model.UserServiceDtos.*;

/** Separate settings file; all access is serialized by UserService. */
final class UserSettingsStore {
    private final Path file;
    private final JsonMapper json = JsonMapper.builder().build();

    UserSettingsStore(String filename) { file = Path.of(filename).toAbsolutePath(); }

    UserSettingsResponse get(String userId) {
        return find(read(), userId);
    }

    UserSettingsResponse update(String userId, UpdateUserSettingsRequest request) {
        List<UserSettingsResponse> settings = read();
        UserSettingsResponse current = find(settings, userId);
        UserSettingsResponse updated = new UserSettingsResponse(userId,
                request.theme() == null ? current.theme() : request.theme(),
                request.timezone() == null ? current.timezone() : request.timezone());
        settings.removeIf(value -> value.userId().equals(userId));
        settings.add(updated);
        write(settings);
        return updated;
    }

    void delete(String userId) {
        List<UserSettingsResponse> settings = read();
        if (settings.removeIf(value -> value.userId().equals(userId))) write(settings);
    }

    private static UserSettingsResponse find(List<UserSettingsResponse> settings, String userId) {
        for (UserSettingsResponse value : settings) {
            if (value.userId().equals(userId)) return value;
        }
        return new UserSettingsResponse(userId, "system", "UTC");
    }

    private List<UserSettingsResponse> read() {
        try {
            String content;
            try { content = Files.readString(file); }
            catch (NoSuchFileException exception) { return new ArrayList<>(); }
            UserSettingsResponse[] stored = json.readValue(content, UserSettingsResponse[].class);
            if (stored == null) throw new IllegalArgumentException("Expected an array");
            Set<String> ids = new HashSet<>();
            for (UserSettingsResponse settings : stored) {
                if (settings == null || settings.userId() == null
                        || !UUID.fromString(settings.userId()).toString().equals(settings.userId())
                        || !ids.add(settings.userId())) {
                    throw new IllegalArgumentException("Invalid settings record");
                }
                validateTheme(settings.theme());
                validateTimezone(settings.timezone());
            }
            return new ArrayList<>(Arrays.asList(stored));
        } catch (IOException | JacksonException | IllegalArgumentException exception) {
            throw new UserStorageException(exception);
        }
    }

    private void write(List<UserSettingsResponse> settings) {
        Path temporary = null;
        try {
            Files.createDirectories(file.getParent());
            if (Files.getFileStore(file.getParent()).supportsFileAttributeView("posix")) {
                temporary = Files.createTempFile(file.getParent(), "user-settings-", ".tmp",
                        PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
            } else {
                temporary = Files.createTempFile(file.getParent(), "user-settings-", ".tmp");
            }
            Files.writeString(temporary, json.writerWithDefaultPrettyPrinter().writeValueAsString(settings));
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | JacksonException exception) {
            throw new UserStorageException(exception);
        } finally {
            if (temporary != null) {
                try { Files.deleteIfExists(temporary); } catch (IOException ignored) { /* Best effort cleanup. */ }
            }
        }
    }

    static void validateTheme(String theme) {
        if (theme == null || !Set.of("system", "light", "dark").contains(theme)) {
            throw new IllegalArgumentException("theme must be system, light or dark");
        }
    }

    static void validateTimezone(String timezone) {
        if (timezone == null || timezone.isBlank() || timezone.length() > 100) {
            throw new IllegalArgumentException("timezone must be a valid time zone ID");
        }
        try { ZoneId.of(timezone); }
        catch (DateTimeException exception) {
            throw new IllegalArgumentException("timezone must be a valid time zone ID");
        }
    }
}
