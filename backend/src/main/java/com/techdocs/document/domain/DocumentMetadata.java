package com.techdocs.document.domain;

import java.util.List;

/** Metadatos de un documento, ya validados. */
public record DocumentMetadata(String title, String author, String category, List<String> tags, String version) {
}
