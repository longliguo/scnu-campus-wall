package edu.scnu.campuswall.api.dto;

import java.util.List;

public record PageResponseDTO<T>(List<T> items, boolean hasMore, String nextCursor) {
    public PageResponseDTO(List<T> items, boolean hasMore) {
        this(items, hasMore, null);
    }
}
