# User service

Part of the Movie Ratings Platform, a Maven multi-module Spring Boot project. Build with JDK 27 and Maven 3.6.3 or later. Run the commands below from the repository root.

Request and response DTOs are public nested records in `UserServiceDtos` in this service's `model` package. For example, import `com.movieratings.userservice.model.UserServiceDtos.CreateUserRequest`. Record fields, validation and JSON formats are defined on the individual nested records.

The user service follows `IUser` → `UserService` → `UserController`, with request/response records in `model`. It runs independently on port 8083 and requires no database or other services:

```sh
mvn -f user-service/pom.xml spring-boot:run
mvn -f user-service/pom.xml test
```

| Method | Path | Behavior |
| --- | --- | --- |
| POST | `/users` | Create an account; returns 201 with `userId`, `username`, `createdAt` |
| POST | `/users/login` | Authenticate; returns `accessToken`, `tokenType`, `expiresAt`, and `user` |
| POST | `/users/logout` | Revoke the supplied bearer session; returns 204, including repeated logout |
| GET | `/users/me` | Get the authenticated account |
| PUT | `/users/me/password` | Change password using `currentPassword` and `newPassword`; returns 204 and revokes all account sessions |
| DELETE | `/users/me` | Delete the authenticated account using `{ "password": "..." }`; returns 204 and revokes all account sessions |
| GET | `/users/me/settings` | Get the authenticated user's global preferences, including defaults |
| PATCH | `/users/me/settings` | Update theme and/or timezone; returns the complete saved settings |
| DELETE | `/users/me/settings` | Reset preferences to defaults; returns 204 |

Create and log in:

```sh
curl -X POST http://localhost:8083/users \
  -H 'Content-Type: application/json' \
  -d '{"username":"alice","password":"a long example password"}'

curl -X POST http://localhost:8083/users/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"alice","password":"a long example password"}'

# Copy accessToken from the login response:
export USER_TOKEN='paste-accessToken-here'
curl http://localhost:8083/users/me -H "Authorization: Bearer $USER_TOKEN"
curl -X POST http://localhost:8083/users/logout -H "Authorization: Bearer $USER_TOKEN"
```

Every endpoint except registration and login requires `Authorization: Bearer <accessToken>`. Account actions always use the authenticated identity; callers cannot supply someone else's user ID. Registration does not log the user in automatically. Multiple sessions are allowed; logout revokes only the supplied session. Password changes and deletion require the current password and revoke every session for that account. A client must log in again after changing its password. Deleting an account frees its username; a subsequent registration receives a new user ID.

Usernames are trimmed and lowercased using `Locale.ROOT`, must contain 3–32 ASCII letters, digits, underscores, dots or hyphens, and must start with a letter, digit or underscore. Uniqueness is case-insensitive. New passwords must be nonblank and 12–128 Java characters; passwords are used exactly as supplied without trimming or case changes. Missing/invalid fields or malformed JSON return 400, duplicate usernames return 409, and invalid credentials or missing/expired tokens return 401 with a `WWW-Authenticate: Bearer` header. Unknown accounts and wrong login passwords share the same error. Errors use sanitized Problem Details. Responses set `Cache-Control: no-store`.

Passwords are salted and hashed using Spring Security's `Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8()`; plaintext passwords and password hashes are never returned by the API. This uses Spring's established [password storage implementation](https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html). Sessions use independent random 256-bit opaque tokens with a fixed expiry, held only in process memory. Accounts survive restarts; sessions do not. Logout requires a well-formed token but succeeds even when that token is already expired or revoked.

| Property | Default |
| --- | --- |
| `server.port` | `8083` |
| `users.storage.file` | `USERS_STORAGE_FILE`, or `data/users.json` |
| `users.settings.storage.file` | `USERS_SETTINGS_STORAGE_FILE`, or `data/user-settings.json`; must differ from the account file |
| `users.session-ttl` | `USERS_SESSION_TTL`, or `12h`; must be positive and at most 30 days |

Accounts are stored as a JSON array, replaced through a temporary file, atomically where supported. Files are owner-readable/writable on POSIX filesystems. A missing file starts empty; corrupt, duplicate or inaccessible data returns a sanitized 500 and is never silently reset. Run one user-service instance per storage file; synchronized operations serialize account and session changes within that instance. Protect the storage directory and its backups as credential data. Tests use temporary files, a controllable clock, and in-process MVC, without external infrastructure.

Global preferences belong to an individual account and can be accessed wherever the client uses that account. `UserSettingsResponse` contains `userId`, `theme` and `timezone`. New accounts and accounts with no saved settings return `theme: "system"` and `timezone: "UTC"`; reading defaults does not create a settings file. Allowed themes are `system`, `light`, and `dark` (case-sensitive). Timezones must be valid Java `ZoneId` values, such as `America/New_York`, `Asia/Seoul`, `UTC`, or `+05:30`; blank values and IDs longer than 100 characters are rejected. The timezone preference is returned to clients; it does not change server clocks or the UTC timestamps used for accounts and sessions.

```sh
curl -X PATCH http://localhost:8083/users/me/settings \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"theme":"dark","timezone":"America/New_York"}'

curl http://localhost:8083/users/me/settings -H "Authorization: Bearer $USER_TOKEN"
```

`UpdateUserSettingsRequest` supports partial updates: omitted or null fields keep their current values, and at least one non-null field is required. Invalid updates return 400 without changing either file. Use `DELETE /users/me/settings` to reset both values. All settings endpoints require a live bearer session and derive the owner from that session, so a caller cannot select another account's settings. Settings survive logout, password changes and application restarts, and are stored as a JSON array in the separate settings file, for example:

```json
[
  { "userId": "b145ed4b-2d69-4c59-b804-f352dc15ff73", "theme": "dark", "timezone": "America/New_York" }
]
```

Settings use the same temporary-file replacement, POSIX file permissions, single-instance ownership and sanitized storage errors as accounts. Corrupt or inaccessible settings fail reads, updates and resets instead of silently returning defaults. Account deletion removes saved settings before deleting the account; a settings failure leaves the account intact. Changes across the two files are not transactional: if settings removal succeeds but writing the account file fails, the account remains with default settings and its sessions remain valid. Password confirmation occurs before either file changes.

This service manages its own accounts and sessions. Ratings and catalog still accept caller-provided user IDs; they do not yet validate these bearer tokens. Account deletion does not remove ratings or catalog search history. A deployment needs HTTPS, login rate limiting at ingress, and authentication integration in those services before exposing private user data. Email verification and password recovery are not included because no email provider or verified account contact is configured.
