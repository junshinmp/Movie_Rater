# Movie Ratings Platform

A Maven multi-module Spring Boot project. Build with JDK 25 or later and Maven 3.6.3 or later.

## Ratings service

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

### Ratings DTO contracts

The controller and `IRatings` service interface use `RatingRequestDTO` for create/update requests, `RatingResponseDTO` for individual ratings (and lists of ratings), and `MovieRatingSummaryResponseDTO` for summaries. These records live in the ratings service's `model` package. Validation belongs to the request DTO; response DTOs describe returned data. Read/delete identifiers remain path parameters, and successful deletes return HTTP 204 with no response body. JSON field names and file format are unchanged.

## Movie info service

`movie-info-service` is the only service that contacts TMDB. It adapts the supplied `TMDBService` implementation into the same interface/service/controller/DTO structure as ratings: `IMovieInfo` → `TMDBService` → `MovieInfoController`, with validated request and response records in `model`.

Start it on port 8082 with your TMDB **v3 API key** in the environment:

```sh
export TMDB_API_KEY='your-tmdb-api-key'
mvn -f movie-info-service/pom.xml spring-boot:run
```

`tmdb.api-key=${TMDB_API_KEY:}` resolves the credential at runtime; no credential is embedded in source. This is an API key passed as TMDB's `api_key` query parameter, rather than a bearer read-access token. `tmdb.base-url` defaults to `https://api.themoviedb.org/3` and can be overridden for testing. Do not enable HTTP request URL logging that would expose query credentials. Missing credentials return a sanitized 502 on metadata requests; they do not prevent startup.

| Method | Path | Behavior |
| --- | --- | --- |
| GET | `/movie-info/movies/search?query=alien&page=1` | Movie-only search for catalog clients |
| GET | `/movie-info/movies/{movieId}` | Movie-only details; 404 for missing movies, with no TV fallback |
| GET | `/movie-info/media/search?query=alien&page=1` | Adapted `searchMedia`: multi-search returning movies and TV shows |
| GET | `/movie-info/media/{mediaId}` | Adapted `mediaFromId`: movie lookup, then TV only on a movie 404 |
| GET | `/movie-info/media/{mediaType}/{mediaId}` | Explicit `movie` or `tv` lookup, avoiding ID collisions |
| GET | `/movie-info/media/{mediaId}/exists` | Adapted `mediaExists`: `{ "mediaId": "42", "exists": true }` |

TMDB's movie and TV IDs can overlap. Use typed media lookups when the type is known; the untyped compatibility endpoint prefers movies. Multi-search filters out people and retains TMDB's original pagination totals, so a filtered page can contain fewer results than the upstream page. Adult results are excluded. Search pages default to 1 and must be 1–500; queries must be nonblank and at most 200 characters. IDs must be positive 32-bit integers. The existence endpoint returns false for invalid IDs or when both movie and TV return 404. Provider outages, authentication failures, rate limits, malformed data and timeouts return 502 instead of incorrectly reporting that media does not exist. Invalid requests return 400; missing details return 404. Error responses do not disclose credentials or upstream response bodies.

Movie responses include IDs, title, original title, overview, tagline, release date, runtime, genres, original language, release status, artwork paths, TMDB vote average/count, up to ten cast members and directors. Media DTOs additionally distinguish `mediaType` and `mediaId`; TV details map show names, first air date, episode runtime, season/episode counts and external IMDb ID. Optional unavailable values are null and absent collections are empty. TMDB vote averages use a **0–10** scale; ratings-service scores use **0–5**. Provider connections time out after 3 seconds, and responses after 5 seconds.

Run movie-info tests independently, without credentials or live TMDB access:

```sh
mvn -f movie-info-service/pom.xml test
```

The tests use Spring's in-process HTTP mock. Provider contracts: [TMDB authentication](https://developer.themoviedb.org/docs/authentication-application), [multi-search](https://developer.themoviedb.org/reference/search-multi), [movie search](https://developer.themoviedb.org/reference/search-movie), and [movie details](https://developer.themoviedb.org/reference/movie-details).

## Movie catalog service

The catalog follows the ratings service's `IMovieCatalog` → service → controller structure, with request/response records in `model`. All metadata requests go through movie-info-service over HTTP. The catalog has no TMDB credentials or direct TMDB API client. Redis stores cached responses and each user's recent search text. No frontend is included; recent-search endpoints supply suggestions for a search bar.

Start movie-info-service as above and Redis locally (or configure an existing instance), then start catalog on port 8081:

```sh
redis-server
# In another terminal:
mvn -f movie-catalog-service/pom.xml spring-boot:run
```

| Method | Path | Behavior |
| --- | --- | --- |
| GET | `/catalog/search?query=alien&userId=user-1&page=1` | Paginated movie search; page defaults to 1 |
| GET | `/catalog/movies/{movieId}` | Full movie details using a positive TMDB integer ID |
| GET | `/catalog/users/{userId}/searches/recent` | `{ "userId": "user-1", "searches": ["alien"] }`, newest first |
| DELETE | `/catalog/users/{userId}/searches/recent` | Clear the user's search history; returns 204 |

Catalog movie response DTOs and existing HTTP contracts are unchanged. Search returns `page`, `totalPages`, `totalResults`, and `results`; details include the movie metadata described above. Artwork values are TMDB image paths.

Queries must be nonblank and at most 200 characters; they are trimmed, whitespace is collapsed, and they are lowercased for metadata requests, caching and history. Pages range from 1–500. User IDs are required, case-sensitive, nonblank and at most 128 characters. Search results are shared between users but history is isolated by exact user ID. Every successful search, including a cache hit or an empty result, promotes that query to the front of the user's history. Failed searches are not remembered. Redis updates history atomically, removing duplicates and trimming the list.

| Property | Default |
| --- | --- |
| `catalog.movie-info-base-url` | `MOVIE_INFO_SERVICE_URL`, or `http://localhost:8082` |
| `catalog.search-ttl` | `10m` |
| `catalog.movie-ttl` | `24h` |
| `catalog.recent-search-limit` | `10` (1–100) |
| `catalog.recent-search-ttl` | `30d`, renewed on each successful history update |
| `spring.data.redis.host` | `REDIS_HOST`, or `localhost` |
| `spring.data.redis.port` | `REDIS_PORT`, or `6379` |

Other standard Spring Redis settings, including password and TLS, can be set normally. Catalog's movie-info-service connection timeout is 3 seconds and response timeout is 15 seconds. Redis connect and command timeouts default to 1 second. Cache hits require no metadata request. Response-cache failures fall back to movie-info-service; history writes are best effort so searching still works during a Redis outage. Explicit history reads/deletes return 503 when Redis is unavailable. Invalid requests return 400, missing movies 404, and movie-info-service failures (including connection failures or provider errors) 502. Errors are not cached, and no direct TMDB fallback exists.

History remains available across application restarts while Redis retains it, until expiry or eviction. Configure Redis persistence separately if history must survive Redis restarts. Authentication is not configured, matching the ratings service; callers currently supply user IDs. A deployed application must bind history access to its authenticated user.

Run catalog tests independently, without movie-info-service, credentials or external Redis:

```sh
mvn -f movie-catalog-service/pom.xml test
```

HTTP tests use Spring's in-process mock. The Redis integration test is opt-in and requires a disposable local instance:

```sh
redis-server --port 16379 --save '' --appendonly no
# In another terminal:
REDIS_TEST_PORT=16379 mvn -f movie-catalog-service/pom.xml test
```
