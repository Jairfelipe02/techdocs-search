package com.techdocs.document.api;

import java.util.List;

/**
 * Página genérica de resultados.
 *
 * @param <T> tipo de elemento
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
}
