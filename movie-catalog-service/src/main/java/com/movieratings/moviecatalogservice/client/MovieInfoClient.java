package com.movieratings.moviecatalogservice.client;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;
import com.movieratings.moviecatalogservice.config.CatalogProperties;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.*;
import com.movieratings.moviecatalogservice.service.*;

/** Catalog metadata requests always go through movie-info-service. */
@Component
public class MovieInfoClient implements MovieProvider {
    private final RestClient client;

    @Autowired
    public MovieInfoClient(CatalogProperties properties) { this(properties, httpBuilder()); }

    private static RestClient.Builder httpBuilder() {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(15));
        return RestClient.builder().requestFactory(factory);
    }

    MovieInfoClient(CatalogProperties properties, RestClient.Builder builder) {
        client = builder.baseUrl(properties.movieInfoBaseUrl()).build();
    }

    @Override
    public MovieSearchResponse search(String query, int page) {
        return fetch("/movie-info/movies/search?query={query}&page={page}",
                MovieSearchResponse.class, false, query, page);
    }

    @Override
    public MovieDetailsResponse movie(String movieId) {
        return fetch("/movie-info/movies/{movieId}", MovieDetailsResponse.class, true, movieId);
    }

    private <T> T fetch(String uri, Class<T> type, boolean movie, Object... variables) {
        try {
            T response = client.get().uri(uri, variables).retrieve().body(type);
            if (response == null) throw new MovieProviderException(null);
            if (response instanceof MovieSearchResponse search
                    && (search.page() < 1 || search.results() == null)) throw new MovieProviderException(null);
            if (response instanceof MovieDetailsResponse details
                    && (details.movieId() == null || details.title() == null)) throw new MovieProviderException(null);
            return response;
        } catch (HttpClientErrorException.NotFound exception) {
            if (movie) throw new MovieNotFoundException();
            throw new MovieProviderException(exception);
        } catch (RestClientException exception) {
            throw new MovieProviderException(exception);
        }
    }
}
