package com.techdocs.document.service;

import java.util.List;

/** Página de resultados de búsqueda con metadatos de paginación y tiempo de ejecución. */
public record SearchPage(List<SearchHit> hits, long totalElements, int page, int size, long tookMs) {

    /** Total de páginas disponibles. */
    public int totalPages() {
        return size == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
    }
}
