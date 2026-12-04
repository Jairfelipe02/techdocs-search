package com.techdocs.document.extract;

/** Limpieza común del texto extraído. */
final class TextNormalizer {

    private TextNormalizer() {
    }

    /** Elimina caracteres nulos y unifica saltos de línea. */
    static String normalize(String text) {
        return text.replace("\u0000", "")
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .strip();
    }
}
