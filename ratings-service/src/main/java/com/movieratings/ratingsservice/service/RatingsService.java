package com.movieratings.ratingsservice.service;

import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import com.movieratings.ratingsservice.IRatings;
import com.movieratings.ratingsservice.model.*;

/** File-backed storage for a single application instance. */
@Service
public class RatingsService implements IRatings {
    private final Path file;
    private final JsonMapper json = JsonMapper.builder().build();

    public RatingsService(@Value("${ratings.storage.file:data/ratings.json}") String filename) {
        file = Path.of(filename).toAbsolutePath();
    }

    @Override
    public synchronized RatingResponseDTO saveRating(RatingRequestDTO request) {
        validateRequest(request);
        List<RatingResponseDTO> ratings = readRatings();
        RatingResponseDTO saved = new RatingResponseDTO(request.movieId(), request.userId(), request.rating());
        for (int i = 0; i < ratings.size(); i++) {
            RatingResponseDTO rating = ratings.get(i);
            if (rating.userId().equals(request.userId()) && rating.movieId().equals(request.movieId())) {
                ratings.set(i, saved);
                writeRatings(ratings);
                return saved;
            }
        }
        ratings.add(saved);
        writeRatings(ratings);
        return saved;
    }

    @Override
    public synchronized RatingResponseDTO getRating(String userId, String movieId) {
        validateId(userId, "userId");
        validateId(movieId, "movieId");
        for (RatingResponseDTO rating : readRatings()) {
            if (rating.userId().equals(userId) && rating.movieId().equals(movieId)) return rating;
        }
        throw new RatingNotFoundException(userId, movieId);
    }

    @Override
    public synchronized List<RatingResponseDTO> getUserRatings(String userId) {
        validateId(userId, "userId");
        List<RatingResponseDTO> result = new ArrayList<>();
        for (RatingResponseDTO rating : readRatings()) {
            if (rating.userId().equals(userId)) result.add(rating);
        }
        return List.copyOf(result);
    }

    @Override
    public synchronized List<RatingResponseDTO> getMovieRatings(String movieId) {
        validateId(movieId, "movieId");
        List<RatingResponseDTO> result = new ArrayList<>();
        for (RatingResponseDTO rating : readRatings()) {
            if (rating.movieId().equals(movieId)) result.add(rating);
        }
        return List.copyOf(result);
    }

    @Override
    public synchronized MovieRatingSummaryResponseDTO getMovieSummary(String movieId) {
        List<RatingResponseDTO> ratings = getMovieRatings(movieId);
        double total = 0;
        for (RatingResponseDTO rating : ratings) total += rating.rating();
        Double average = ratings.isEmpty() ? null : total / ratings.size();
        return new MovieRatingSummaryResponseDTO(movieId, ratings.size(), average);
    }

    @Override
    public synchronized void deleteRating(String userId, String movieId) {
        validateId(userId, "userId");
        validateId(movieId, "movieId");
        List<RatingResponseDTO> ratings = readRatings();
        for (int i = 0; i < ratings.size(); i++) {
            RatingResponseDTO rating = ratings.get(i);
            if (rating.userId().equals(userId) && rating.movieId().equals(movieId)) {
                ratings.remove(i);
                writeRatings(ratings);
                return;
            }
        }
        throw new RatingNotFoundException(userId, movieId);
    }

    private List<RatingResponseDTO> readRatings() {
        try {
            String content;
            try {
                content = Files.readString(file);
            } catch (NoSuchFileException exception) {
                return new ArrayList<>();
            }
            RatingRequestDTO[] stored = json.readValue(content, RatingRequestDTO[].class);
            if (stored == null) throw new IllegalArgumentException("Expected a JSON array");
            List<RatingResponseDTO> ratings = new ArrayList<>();
            for (RatingRequestDTO request : stored) {
                validateRequest(request);
                for (RatingResponseDTO existing : ratings) {
                    if (existing.userId().equals(request.userId()) && existing.movieId().equals(request.movieId())) {
                        throw new IllegalArgumentException("Duplicate rating in file");
                    }
                }
                ratings.add(new RatingResponseDTO(request.movieId(), request.userId(), request.rating()));
            }
            return ratings;
        } catch (IOException | JacksonException | IllegalArgumentException exception) {
            throw new RatingsStorageException("Unable to read ratings file", exception);
        }
    }

    private void writeRatings(List<RatingResponseDTO> ratings) {
        Path temporary = null;
        try {
            Files.createDirectories(file.getParent());
            temporary = Files.createTempFile(file.getParent(), "ratings-", ".tmp");
            Files.writeString(temporary, json.writerWithDefaultPrettyPrinter().writeValueAsString(ratings));
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | JacksonException exception) {
            throw new RatingsStorageException("Unable to write ratings file", exception);
        } finally {
            if (temporary != null) {
                try { Files.deleteIfExists(temporary); } catch (IOException ignored) { /* Best effort cleanup. */ }
            }
        }
    }

    private static void validateRequest(RatingRequestDTO request) {
        if (request == null) throw new IllegalArgumentException("Rating request is required");
        validateId(request.userId(), "userId");
        validateId(request.movieId(), "movieId");
        if (request.rating() == null || !Double.isFinite(request.rating())
                || request.rating() < 0 || request.rating() > 5) {
            throw new IllegalArgumentException("rating must be a finite number between 0 and 5");
        }
    }

    private static void validateId(String id, String field) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException(field + " must not be blank");
    }
}
