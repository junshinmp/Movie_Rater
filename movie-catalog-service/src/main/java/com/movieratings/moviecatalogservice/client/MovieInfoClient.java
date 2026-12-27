package com.movieratings.moviecatalogservice.client;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.movieratings.moviecatalogservice.config.CatalogProperties;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.MovieDetailsResponse;
import com.movieratings.moviecatalogservice.model.MovieCatalogServiceDtos.MovieSearchResponse;
import com.movieratings.moviecatalogservice.service.MovieNotFoundException;
import com.movieratings.moviecatalogservice.service.MovieProviderException;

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
            // Get the response from calling the 
            T response = client.get().uri(uri, variables).retrieve().body(type);
            
            // If there is no proper response, throw an exception
            if (response == null) {
                throw new MovieProviderException(null);
            }
            
            // If there are no results from the search, throw an exception
            if (response instanceof MovieSearchResponse search
                    && (search.page() < 1 || search.results() == null)) {
                throw new MovieProviderException(null);
            }
            
            // If 
            if (response instanceof MovieDetailsResponse details
                    && (details.movieId() == null || details.title() == null)){
                throw new MovieProviderException(null);
            }

            return response;
        } catch (HttpClientErrorException.NotFound exception) {
            if (movie) throw new MovieNotFoundException();
            throw new MovieProviderException(exception);
        } catch (RestClientException exception) {
            throw new MovieProviderException(exception);
        }
    }
}
