# Movie catalog service

Part of the Movie Ratings Platform, a Maven multi-module Spring Boot project. Build with JDK 27 and Maven 3.6.3 or later. Run the commands below from the repository root.

Request and response DTOs are public nested records in `MovieCatalogServiceDtos` in this service's `model` package. For example, import `com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.MovieSearchRequest`. Record fields, validation and JSON formats are defined on the individual nested records.

The catalog follows the ratings service's `IMovieCatalog` → service → controller structure, with request/response records in `model`. All metadata requests go through movie-info-service over HTTP. The catalog has no TMDB credentials or direct TMDB API client. Redis stores cached responses and each user's recent search text. No frontend is included; recent-search endpoints supply suggestions for a search bar.

Start [movie-info-service](../movie-info-service/README.md) and Redis locally (or configure an existing instance), then start catalog on port 8081:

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

Catalog movie response DTOs and existing HTTP contracts are unchanged. Search returns `page`, `totalPages`, `totalResults`, and `results`; details include the movie metadata described in the [movie-info-service README](../movie-info-service/README.md). Artwork values are TMDB image paths.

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
