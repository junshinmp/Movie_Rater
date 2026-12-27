package com.movieratings.moviecatalogservice.model;

import java.util.List;

/** Search text in newest-first order, suitable for search-bar suggestions. */
public record RecentSearchesResponseDTO(String userId, List<String> searches) {}
