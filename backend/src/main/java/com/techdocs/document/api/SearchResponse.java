package com.techdocs.document.api;

import com.techdocs.document.service.SearchPage;

/** Respuesta de búsqueda: página de resultados y tiempo de ejecución en el servidor. */
public record SearchResponse(PageResponse<SearchHitResponse> results, long tookMs) {

    /** Construye la respuesta a partir de la página del servicio. */
    public static SearchResponse from(SearchPage page) {
        PageResponse<SearchHitResponse> results = new PageResponse<>(
                page.hits().stream().map(SearchHitResponse::from).toList(),
                page.page(), page.size(), page.totalElements(), page.totalPages());
        return new SearchResponse(results, page.tookMs());
    }
}
