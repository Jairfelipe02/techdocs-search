package com.techdocs.document.extract;

import com.techdocs.document.domain.FileType;

/** Estrategia de extracción de texto para un tipo de archivo. */
public interface TextExtractor {

    /** Indica si esta estrategia maneja el tipo dado. */
    boolean supports(FileType type);

    /**
     * Extrae el texto plano del archivo.
     *
     * @param data bytes del archivo
     * @return texto extraído
     */
    String extract(byte[] data);
}
