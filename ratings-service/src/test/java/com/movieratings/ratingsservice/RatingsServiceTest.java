package com.movieratings.ratingsservice;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import com.movieratings.ratingsservice.model.*;
import com.movieratings.ratingsservice.service.*;
import static org.assertj.core.api.Assertions.*;

class RatingsServiceTest {
    @org.junit.jupiter.api.io.TempDir java.nio.file.Path directory;
    private IRatings service;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        service = new RatingsService(directory.resolve("ratings.json").toString());
    }

    @Test
    void persistsUpdatesAndDeletionsAcrossServiceInstances() throws Exception {
        String filename = directory.resolve("ratings.json").toString();
        service.saveRating(new RatingRequestDTO("m", "u", 4.0));
        IRatings restarted = new RatingsService(filename);
        assertThat(restarted.getRating("u", "m").rating()).isEqualTo(4.0);
        restarted.saveRating(new RatingRequestDTO("m", "u", 2.0));
        assertThat(service.getRating("u", "m").rating()).isEqualTo(2.0);
        restarted.deleteRating("u", "m");
        assertThat(new RatingsService(filename).getMovieRatings("m")).isEmpty();
        assertThat(java.nio.file.Files.readString(directory.resolve("ratings.json"))).contains("[").contains("]");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "null", "{}", "[null]", "[{\"movieId\":\"m\",\"userId\":\"u\"}]"})
    void corruptFileIsNeverOverwritten(String content) throws Exception {
        var file = directory.resolve("ratings.json");
        java.nio.file.Files.writeString(file, content);
        assertThatThrownBy(() -> service.saveRating(new RatingRequestDTO("m", "u", 3.0)))
                .isInstanceOf(RatingsStorageException.class);
        assertThat(java.nio.file.Files.readString(file)).isEqualTo(content);
    }

    @Test
    void createsParentDirectoriesAndReportsWriteFailures() throws Exception {
        var nested = directory.resolve("nested/ratings.json");
        new RatingsService(nested.toString()).saveRating(new RatingRequestDTO("m", "u", 1.0));
        assertThat(nested).exists();
        var blocker = directory.resolve("blocker");
        java.nio.file.Files.writeString(blocker, "occupied");
        assertThatThrownBy(() -> new RatingsService(blocker.resolve("ratings.json").toString())
                .saveRating(new RatingRequestDTO("m", "u", 1.0))).isInstanceOf(RatingsStorageException.class);
    }

    @Test
    void replacesOnlyTheSameUserAndMovie() {
        service.saveRating(new RatingRequestDTO("m1", "u1", 3.0));
        service.saveRating(new RatingRequestDTO("m1", "u2", 2.0));
        service.saveRating(new RatingRequestDTO("m2", "u1", 1.0));
        RatingResponseDTO updated = service.saveRating(new RatingRequestDTO("m1", "u1", 5.0));
        assertThat(service.getRating("u1", "m1")).isEqualTo(updated);
        assertThat(service.getUserRatings("u1")).extracting(RatingResponseDTO::movieId).containsExactly("m1", "m2");
        assertThat(service.getMovieRatings("m1")).extracting(RatingResponseDTO::userId).containsExactly("u1", "u2");
        assertThat(service.getMovieSummary("m1")).isEqualTo(new MovieRatingSummaryResponseDTO("m1", 2, 3.5));
    }

    @Test
    void deletionUpdatesSummariesAndPreservesOtherRatings() {
        service.saveRating(new RatingRequestDTO("m", "u1", 5.0));
        service.saveRating(new RatingRequestDTO("m", "u2", 0.0));
        service.deleteRating("u1", "m");
        assertThat(service.getMovieSummary("m")).isEqualTo(new MovieRatingSummaryResponseDTO("m", 1, 0.0));
        assertThatThrownBy(() -> service.getRating("u1", "m")).isInstanceOf(RatingNotFoundException.class);
        assertThatThrownBy(() -> service.deleteRating("u1", "m")).isInstanceOf(RatingNotFoundException.class);
        service.deleteRating("u2", "m");
        assertThat(service.getMovieSummary("m")).isEqualTo(new MovieRatingSummaryResponseDTO("m", 0, null));
    }

    @Test
    void returnsEmptyImmutableListsForUnknownIds() {
        assertThat(service.getUserRatings("unknown")).isEmpty();
        assertThat(service.getMovieRatings("unknown")).isEmpty();
        assertThatThrownBy(() -> service.getUserRatings("unknown").add(new RatingResponseDTO("m", "u", 1)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, 5.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void rejectsInvalidScores(double score) {
        assertThatThrownBy(() -> service.saveRating(new RatingRequestDTO("m", "u", score)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(service.getUserRatings("u")).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void rejectsInvalidIds(String id) {
        assertThatThrownBy(() -> service.saveRating(new RatingRequestDTO(id, "u", 1.0))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.saveRating(new RatingRequestDTO("m", id, 1.0))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.getUserRatings(id)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.getMovieRatings(id)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.getRating(id, "m")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.deleteRating("u", id)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMissingRequestAndScore() {
        assertThatThrownBy(() -> service.saveRating(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.saveRating(new RatingRequestDTO("m", "u", null))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void requestGettersPreserveDistinctIds() {
        var request = new RatingRequestDTO("movie", "user", 4.5);
        assertThat(request.getMovieId()).isEqualTo("movie");
        assertThat(request.getUserId()).isEqualTo("user");
        assertThat(request.getRating()).isEqualTo(4.5);
    }

    @Test
    void concurrentUpdatesKeepOneRatingPerUserAndMovie() {
        java.util.stream.IntStream.range(0, 100).parallel().forEach(i ->
                service.saveRating(new RatingRequestDTO("m", "u" + (i % 10), (double) (i % 6))));
        assertThat(service.getMovieRatings("m")).hasSize(10);
        assertThat(service.getMovieSummary("m").count()).isEqualTo(10);
    }
}
