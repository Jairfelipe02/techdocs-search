package com.techdocs.document.service;

import java.util.List;

import com.techdocs.document.domain.DocumentEntity;

/** Resultado de búsqueda: documento más título y fragmentos resaltados. */
public record SearchHit(DocumentEntity document, String titleHighlight, List<String> fragments) {
}
