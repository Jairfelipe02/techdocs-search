package com.techdocs.document.domain;

import java.util.Locale;
import java.util.Optional;

/** Formatos de archivo soportados. */
public enum FileType {
    TXT("txt"),
    MD("md"),
    PDF("pdf");

    private final String extension;

    FileType(String extension) {
        this.extension = extension;
    }

    /**
     * Resuelve el tipo a partir del nombre de archivo.
     *
     * @param fileName nombre original del archivo
     * @return el tipo soportado, o vacío si la extensión no es válida
     */
    public static Optional<FileType> fromFileName(String fileName) {
        if (fileName == null) {
            return Optional.empty();
        }
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return Optional.empty();
        }
        String ext = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
        for (FileType type : values()) {
            if (type.extension.equals(ext)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }

    public String extension() {
        return extension;
    }
}
