package de.edameh.nachricht.dto;

import java.util.List;

public record NachrichtenSeiteResponse(

        List<NachrichtResponse> content,
        int page,
        int size ,
        long totalElements,
        int totalPages
) {
}
