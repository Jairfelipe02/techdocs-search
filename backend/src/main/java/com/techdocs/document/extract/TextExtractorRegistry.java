package com.techdocs.document.extract;

import java.util.List;

import org.springframework.stereotype.Component;

import com.techdocs.config.AppProperties;
import com.techdocs.document.domain.FileType;

/** Selecciona la estrategia de extracción adecuada para cada tipo y limita el tamaño del texto. */
@Component
public class TextExtractorRegistry {

    private final List<TextExtractor> extractors;
    private final int maxTextChars;

    public TextExtractorRegistry(List<TextExtractor> extractors, AppProperties properties) {
        this.extractors = List.copyOf(extractors);
        this.maxTextChars = properties.upload().maxTextChars();
    }

    /**
     * Extrae el texto del archivo usando el extractor del tipo indicado.
     *
     * @param type tipo de archivo
     * @param data bytes del archivo
     * @return texto extraído
     */
    public String extract(FileType type, byte[] data) {
        String text = extractors.stream()
                .filter(extractor -> extractor.supports(type))
                .findFirst()
                .orElseThrow(() -> new TextExtractionException("Tipo no soportado: " + type))
                .extract(data);
        if (text.length() > maxTextChars) {
            throw new TextExtractionException("El texto extraído supera el máximo permitido");
        }
        return text;
    }
}
