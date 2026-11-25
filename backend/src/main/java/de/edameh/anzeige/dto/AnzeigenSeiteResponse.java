package de.edameh.anzeige.dto;

import java.util.List;

public record AnzeigenSeiteResponse(
        List<AnzeigeListenEintragResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
