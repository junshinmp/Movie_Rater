package com.movieratings.userservice.service;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.*;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Access is serialized by UserService. One process may own a storage file. */
final class UserStore {
    private final Path file;
    private final JsonMapper json = JsonMapper.builder().build();

    UserStore(String filename) { file = Path.of(filename).toAbsolutePath(); }

    List<StoredUser> read() {
        try {
            String content;
            try { content = Files.readString(file); }
            catch (NoSuchFileException exception) { return new ArrayList<>(); }
            StoredUser[] stored = json.readValue(content, StoredUser[].class);
            if (stored == null) throw new IllegalArgumentException("Expected an array");
            Set<String> ids = new HashSet<>();
            Set<String> names = new HashSet<>();
            for (StoredUser user : stored) {
                if (user == null || user.userId() == null || user.createdAt() == null
                        || !UUID.fromString(user.userId()).toString().equals(user.userId())
                        || !UserService.normalizeUsername(user.username()).equals(user.username())
                        || user.passwordHash() == null || !user.passwordHash().matches("[0-9a-f]{96}")
                        || !ids.add(user.userId()) || !names.add(user.username())) {
                    throw new IllegalArgumentException("Invalid user record");
                }
            }
            return new ArrayList<>(Arrays.asList(stored));
        } catch (IOException | JacksonException | IllegalArgumentException exception) {
            throw new UserStorageException(exception);
        }
    }

    void write(List<StoredUser> users) {
        Path temporary = null;
        try {
            Files.createDirectories(file.getParent());
            if (Files.getFileStore(file.getParent()).supportsFileAttributeView("posix")) {
                temporary = Files.createTempFile(file.getParent(), "users-", ".tmp",
                        PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
            } else {
                temporary = Files.createTempFile(file.getParent(), "users-", ".tmp");
            }
            Files.writeString(temporary, json.writerWithDefaultPrettyPrinter().writeValueAsString(users));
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
}
