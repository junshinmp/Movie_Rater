# Movie Ratings Platform

A web application for browsing movies and TV shows, submitting movie ratings, and managing user accounts and preferences. The backend uses four **Spring Boot** services with **TMDB (The Movie Database) API** integration and **Redis** caching. A **React + Vite** frontend is planned and will be implemented separately.

---

## Tech Stack

* **Frontend (planned):** React, Vite, JavaScript (JSX), CSS
* **Backend:** Java 27, Spring Boot 4.2.0, Spring Web MVC, Maven
* **Storage:** JSON files for accounts, preferences, and ratings; Redis for catalog caching and recent searches
* **Authentication:** Opaque bearer sessions and Spring Security password hashing in the user service
* **External Services:** TMDB API for movie and TV metadata
* **Testing:** JUnit, Spring MVC and HTTP mocks, and an optional Redis integration test

---

## Project Structure

```text
Movie_Rater/
├── pom.xml                      # Parent Maven build for all backend services
├── movie-info-service/          # TMDB integration (port 8082)
│   ├── src/main/java/           # Interface, controller, service, DTOs, and configuration
│   ├── src/main/resources/      # TMDB configuration and application properties
│   ├── src/test/java/           # Provider, controller, and application tests
│   └── README.md
├── movie-catalog-service/       # Movie catalog, caching, and recent searches (port 8081)
│   ├── src/main/java/           # Interface, controller, service, HTTP client, cache, and DTOs
│   ├── src/main/resources/      # Catalog and Redis configuration
│   ├── src/test/java/
│   └── README.md
├── ratings-service/             # Movie ratings and summaries (port 8080)
│   ├── src/main/java/           # Interface, controller, file-backed service, and DTOs
│   ├── src/test/java/
│   └── README.md
└── user-service/                # Accounts, sessions, and preferences (port 8083)
    ├── src/main/java/           # Interface, controller, services, storage, and DTOs
    ├── src/main/resources/      # Storage and session configuration
    ├── src/test/java/
    └── README.md
```

Planned frontend structure, following the example application:

```text
Movie_Rater_Frontend/           # Planned React + Vite client; not yet included
├── src/
│   ├── Components/              # Header, MediaInfo, ReviewForm, WelcomeDash
│   └── Pages/                   # ReviewPage, SearchMediaPage, UserPage, UserSettings
└── vite.config.js
```

Controllers and their services implement the same operation interfaces: `IMovieInfo`, `IMovieCatalog`, `IRatings`, and `IUser`. Each service defines its request and response records in its own `model` package. Provider URI selection belongs to the Movie Info service implementation.

---

## Features

* **User Management:** Register, log in, log out, view the authenticated account, change passwords, and delete accounts.
* **User Preferences:** Read, update, and reset account theme and timezone settings.
* **Media Search:** Search movie titles or movies and TV together, and retrieve details using TMDB IDs.
* **Movie Catalog:** Cache search results and movie details, and maintain each user's recent searches in Redis.
* **Movie Ratings:** Create or replace a score from 0–5, delete ratings, list ratings by movie or user, and retrieve movie averages.
* **Frontend (planned):** React pages for media search, media details and ratings, user accounts, and settings.

The current ratings API stores numeric scores. Text reviews and comments are not implemented. User-service bearer authentication is implemented; ratings and catalog currently accept caller-provided user IDs and do not validate those sessions.

---

## API Reference (Backend)

### 1. User Endpoints — Port 8083

| Method | Endpoint | Description | Parameters / Body |
| :--- | :--- | :--- | :--- |
| `POST` | `/users` | Register an account | Body: `{ username, password }` |
| `POST` | `/users/login` | Create a bearer session | Body: `{ username, password }` |
| `POST` | `/users/logout` | Revoke the supplied session | Bearer header |
| `GET` | `/users/me` | Get the authenticated account | Bearer header |
| `PUT` | `/users/me/password` | Change password and revoke all account sessions | Bearer header; body: `{ currentPassword, newPassword }` |
| `DELETE` | `/users/me` | Delete the account | Bearer header; body: `{ password }` |
| `GET` | `/users/me/settings` | Get theme and timezone preferences | Bearer header |
| `PATCH` | `/users/me/settings` | Update one or both preferences | Bearer header; body: `{ theme?, timezone? }` |
| `DELETE` | `/users/me/settings` | Reset preferences to defaults | Bearer header |

Authenticated endpoints require `Authorization: Bearer <accessToken>`. See the [User service README](user-service/README.md) for validation, storage, and session behavior.

### 2. Rating Endpoints — Port 8080

| Method | Endpoint | Description | Parameters / Body |
| :--- | :--- | :--- | :--- |
| `POST` | `/ratings` | Create or replace a movie rating | Body: `{ movieId, userId, rating }` |
| `GET` | `/ratings/users/{userId}/movies/{movieId}` | Get a user's rating for a movie | Path: `userId`, `movieId` |
| `DELETE` | `/ratings/users/{userId}/movies/{movieId}` | Delete one rating | Path: `userId`, `movieId` |
| `GET` | `/ratings/users/{userId}` | List a user's ratings | Path: `userId` |
| `GET` | `/ratings/movies/{movieId}` | List ratings for a movie | Path: `movieId` |
| `GET` | `/ratings/movies/{movieId}/summary` | Get rating count and average | Path: `movieId` |

See the [Ratings service README](ratings-service/README.md) for score validation and file persistence.

### 3. Movie Info Endpoints — Port 8082

| Method | Endpoint | Description | Parameters |
| :--- | :--- | :--- | :--- |
| `GET` | `/movie-info/movies/search` | Search movies by title or keywords | Query: `query`, optional `page` |
| `GET` | `/movie-info/movies/{movieId}` | Get movie details | Path: `movieId` |
| `GET` | `/movie-info/media/search` | Search movies and TV shows | Query: `query`, optional `page` |
| `GET` | `/movie-info/media/{mediaId}` | Look up a movie, then TV if the movie is missing | Path: `mediaId` |
| `GET` | `/movie-info/media/{mediaType}/{mediaId}` | Look up a specific media type | Path: `mediaType` (`movie` or `tv`), `mediaId` |
| `GET` | `/movie-info/media/{mediaId}/exists` | Check whether a movie or TV show exists | Path: `mediaId` |

Movie Info is the only service that contacts TMDB. Movie and TV IDs can overlap; use a typed lookup when the media type is known. See the [Movie Info service README](movie-info-service/README.md) for response fields and provider behavior.

### 4. Movie Catalog Endpoints — Port 8081

| Method | Endpoint | Description | Parameters |
| :--- | :--- | :--- | :--- |
| `GET` | `/catalog/search` | Search movies with caching and recent-search tracking | Query: `query`, `userId`, optional `page` |
| `GET` | `/catalog/movies/{movieId}` | Get cached movie details | Path: `movieId` |
| `GET` | `/catalog/users/{userId}/searches/recent` | Get recent searches, newest first | Path: `userId` |
| `DELETE` | `/catalog/users/{userId}/searches/recent` | Clear recent searches | Path: `userId` |

Catalog retrieves metadata through Movie Info and uses Redis for caching and history. See the [Movie Catalog service README](movie-catalog-service/README.md) for TTLs, query normalization, and Redis configuration.

---

## Setup & Installation

### Prerequisites

* JDK 27
* Maven 3.6.3 or later
* Redis for catalog caching and recent searches
* A TMDB v3 API key for live metadata requests
* Node.js and npm when the planned React + Vite frontend is added

Run the following commands from the repository root.

### 1. Backend Setup

Build and test all services:

```bash
mvn verify
```

Start each service in a separate terminal:

```bash
# Movie metadata provider
export TMDB_API_KEY='your-tmdb-api-key'
mvn -f movie-info-service/pom.xml spring-boot:run
```

```bash
# Redis, using its default local port of 6379
redis-server
```

```bash
# Cached catalog and recent searches
mvn -f movie-catalog-service/pom.xml spring-boot:run
```

```bash
# Movie ratings
mvn -f ratings-service/pom.xml spring-boot:run
```

```bash
# Accounts and preferences
mvn -f user-service/pom.xml spring-boot:run
```

User and Ratings run independently. Live catalog metadata requests need Movie Info; recent-search storage needs Redis. Accounts, preferences, and ratings use local JSON files by default. User sessions are held in memory and expire on restart. Storage paths, service URLs, and Redis settings are documented in each service README.

Try a catalog search:

```bash
curl 'http://localhost:8081/catalog/search?query=alien&userId=user-1&page=1'
```

Run all standard tests without live TMDB credentials or external Redis:

```bash
mvn test
```

The live Redis integration test is opt-in; its setup is documented in the [Movie Catalog service README](movie-catalog-service/README.md).

### 2. Frontend Setup (Planned)

The React + Vite frontend will be implemented independently using the Components and Pages structure shown above. Its source, package scripts, API connections, and setup instructions will be added with that implementation.

---

## Status & Roadmap (Incomplete Project)

* [x] Separate Spring Boot services for Users, Ratings, Movie Info, and Movie Catalog
* [x] Shared operation interfaces between controllers and their respective services
* [x] TMDB movie and TV metadata integration
* [x] User registration, bearer sessions, password changes, and account deletion
* [x] Persistent user theme and timezone preferences
* [x] Numeric movie ratings and aggregate summaries
* [x] Redis catalog caching and recent-search history
* [x] Backend unit, controller, application wiring, and integration tests
* [ ] Implement the React + Vite frontend with shared Components and Pages
* [ ] Connect frontend search, ratings, account, and settings flows to the services
* [ ] Integrate user authentication into Ratings and Catalog
* [ ] Configure Docker Compose and Create functionality for easier running.
