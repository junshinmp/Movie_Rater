# Ratings service

Part of the Movie Ratings Platform, a Maven multi-module Spring Boot project. Build with JDK 27 and Maven 3.6.3 or later. Run the commands below from the repository root.

Request and response DTOs are public nested records in `RatingsServiceDtos` in this service's `model` package. For example, import `com.movieratings.ratingsservice.model.RatingsServiceDtos.RatingRequest`. Record fields, validation and JSON formats are defined on the individual nested records.

Run the ratings tests independently from the repository root:

```sh
mvn -f ratings-service/pom.xml test
```

No other modules need to be built or installed. Tests use a fresh temporary JSON file per test and an in-process Spring MVC controller; they require no Redis, database, API keys, network services, or running HTTP server. Maven needs access to its dependencies on the first run.

Build all services:

```sh
mvn verify
```

Start ratings independently (port 8080 by default):

```sh
mvn -f ratings-service/pom.xml spring-boot:run
```

| Method | Path | Behavior |
| --- | --- | --- |
| POST | `/ratings` | Create or replace a user's movie rating; returns 200 with the saved rating |
| GET | `/ratings/users/{userId}/movies/{movieId}` | Get one rating; 404 if missing |
| DELETE | `/ratings/users/{userId}/movies/{movieId}` | Delete one rating; 204 on success, 404 if missing |
| GET | `/ratings/users/{userId}` | List a user's ratings in file order |
| GET | `/ratings/movies/{movieId}` | List a movie's ratings in file order |
| GET | `/ratings/movies/{movieId}/summary` | Return `movieId`, `count`, and `averageRating` |

Example request:

```sh
curl -X POST http://localhost:8080/ratings \
  -H 'Content-Type: application/json' \
  -d '{"movieId":"movie-1","userId":"user-1","rating":4.5}'
```

IDs must be nonblank and are case-sensitive, with no automatic trimming. Scores must be finite numbers from 0 through 5 inclusive; fractional scores are supported. Missing fields, null scores, malformed JSON, and invalid values return 400. A user's subsequent rating of the same movie replaces the previous score. Unknown users/movies return empty lists; an unrated movie has count 0 and a null average.

Ratings are stored as a JSON array in `data/ratings.json`, relative to the process working directory. Every operation reads the file; changes replace it through a temporary file (atomically where supported). A missing file starts empty and is created on the first save. Invalid or unreadable files return a storage error and are never silently reset.

Configure the path with `ratings.storage.file` (or the `RATINGS_STORAGE_FILE` environment variable). For example:

```sh
mvn -f ratings-service/pom.xml spring-boot:run -Dspring-boot.run.arguments=--ratings.storage.file=/tmp/movie-ratings.json
```

Ratings survive restarts. Simple lists and loops handle the records, and synchronized service methods serialize requests within one service instance. Run only one application instance against a given file; cross-process locking is not provided. Movie and user IDs are accepted without contacting the other services. Authentication is not configured.

## Ratings DTO contracts

The controller and `IRatings` service interface use `RatingRequest` for create/update requests, `RatingResponse` for individual ratings (and lists of ratings), and `MovieRatingSummaryResponse` for summaries. These records live in the ratings service's `model` package. Validation belongs to the request DTO; response DTOs describe returned data. Read/delete identifiers remain path parameters, and successful deletes return HTTP 204 with no response body. JSON field names and file format are unchanged.
