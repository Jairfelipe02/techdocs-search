package com.techdocs.document.extract;

/** Fallo al extraer texto de un archivo. */
public class TextExtractionException extends RuntimeException {

    public TextExtractionException(String message, Throwable cause) {
        super(message, cause);
    }

    public TextExtractionException(String message) {
        super(message);
    }
}
