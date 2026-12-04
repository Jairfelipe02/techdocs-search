package com.techdocs.document.extract;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

import org.springframework.stereotype.Component;

import com.techdocs.document.domain.FileType;

/** Extrae texto de archivos TXT y Markdown (UTF-8). */
@Component
public class PlainTextExtractor implements TextExtractor {

    @Override
    public boolean supports(FileType type) {
        return type == FileType.TXT || type == FileType.MD;
    }

    @Override
    public String extract(byte[] data) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(data))
                    .toString();
            return TextNormalizer.normalize(text);
        } catch (CharacterCodingException ex) {
            throw new TextExtractionException("El archivo no está codificado en UTF-8", ex);
        }
    }
}
