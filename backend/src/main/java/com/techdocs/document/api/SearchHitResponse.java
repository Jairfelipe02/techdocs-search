package com.techdocs.document.api;

import java.util.List;

import com.techdocs.document.service.SearchHit;

/** Resultado de búsqueda con resaltado (HTML seguro con etiquetas {@code <mark>}). */
public record SearchHitResponse(DocumentSummaryResponse document, String titleHighlight, List<String> fragments) {

    /** Construye la respuesta a partir del resultado del servicio. */
    public static SearchHitResponse from(SearchHit hit) {
        return new SearchHitResponse(DocumentSummaryResponse.from(hit.document()), hit.titleHighlight(),
                hit.fragments());
    }
}
