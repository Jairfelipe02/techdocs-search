package com.techdocs.document.api;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.techdocs.document.domain.DocumentMetadata;

/** Metadatos recibidos junto con el archivo. */
public record DocumentMetadataRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 100) String author,
        @NotBlank @Size(max = 100) String category,
        @Size(max = 10) List<@NotBlank @Size(max = 30) String> tags,
        @NotBlank @Size(max = 20) @Pattern(regexp = "^[\\w.\\-+]+$", message = "formato de versión inválido")
        String version) {

    /** Convierte la solicitud al modelo de dominio normalizando espacios y tags nulos. */
    public DocumentMetadata toDomain() {
        List<String> cleanTags = tags == null ? List.of() : tags.stream().map(String::strip).distinct().toList();
        return new DocumentMetadata(title.strip(), author.strip(), category.strip(), cleanTags, version.strip());
    }
}
