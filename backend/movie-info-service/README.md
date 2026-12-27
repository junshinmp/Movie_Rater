# Movie info service

Part of the Movie Ratings Platform, a Maven multi-module Spring Boot project. Build with JDK 27 and Maven 3.6.3 or later. Run the commands below from the repository root.

Request and response DTOs are public nested records in `MovieInfoServiceDtos` in this service's `model` package. For example, import `com.movieratings.movieinfoservice.model.MovieInfoServiceDtos.MediaSearchRequest`. Record fields, validation and JSON formats are defined on the individual nested records.

`movie-info-service` is the only service that contacts TMDB. It adapts the supplied `TMDBService` implementation into the same interface/service/controller/DTO structure as ratings: `IMovieInfo` → `TMDBService` → `MovieInfoController`, with validated request and response records in `model`.

`IMovieInfo` accepts only search text (a movie title or keywords), an optional page, and media IDs/types as needed by each operation. Clients and controllers never supply a provider URL. `TMDBService` selects the provider URI from its internal operations and supplies the configured base URL, API key, and provider query parameters.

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
