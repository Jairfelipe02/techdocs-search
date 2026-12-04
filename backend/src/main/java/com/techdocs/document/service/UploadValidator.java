package com.techdocs.document.service;

import java.util.Arrays;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.techdocs.config.AppProperties;
import com.techdocs.document.domain.FileType;
import com.techdocs.shared.error.InvalidRequestException;

/** Valida formato, tamaño y firma real de los archivos recibidos. */
@Component
public class UploadValidator {

    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};
    private static final int TEXT_SAMPLE_BYTES = 8192;
    private static final int MAX_FILE_NAME_LENGTH = 200;
    private static final String DEFAULT_FILE_NAME = "documento";

    private final long maxSizeBytes;

    public UploadValidator(AppProperties properties) {
        this.maxSizeBytes = properties.upload().maxSizeBytes();
    }

    /**
     * Valida el archivo y devuelve su tipo.
     *
     * @param file archivo recibido
     * @param data contenido ya leído en memoria
     * @return tipo de archivo validado
     */
    public FileType validate(MultipartFile file, byte[] data) {
        if (file == null || file.isEmpty() || data.length == 0) {
            throw new InvalidRequestException("El archivo está vacío");
        }
        if (data.length > maxSizeBytes) {
            throw new InvalidRequestException(
                    "El archivo supera el tamaño máximo de " + maxSizeBytes / (1024 * 1024) + " MB");
        }
        FileType type = FileType.fromFileName(file.getOriginalFilename())
                .orElseThrow(() -> new InvalidRequestException("Formato no soportado. Use TXT, MD o PDF"));
        verifySignature(type, data);
        return type;
    }

    /**
     * Elimina rutas y caracteres de control del nombre original.
     *
     * @param originalName nombre enviado por el cliente
     * @return nombre seguro para almacenar
     */
    public String sanitizeFileName(String originalName) {
        String name = originalName == null ? DEFAULT_FILE_NAME : originalName;
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
        name = name.replaceAll("[\\p{Cntrl}<>:\"|?*]", "_").strip();
        if (name.length() > MAX_FILE_NAME_LENGTH) {
            name = name.substring(name.length() - MAX_FILE_NAME_LENGTH);
        }
        return name.isEmpty() ? DEFAULT_FILE_NAME : name;
    }

    private void verifySignature(FileType type, byte[] data) {
        boolean valid = type == FileType.PDF ? startsWith(data, PDF_MAGIC) : looksLikeText(data);
        if (!valid) {
            throw new InvalidRequestException("El contenido no corresponde al formato " + type.extension());
        }
    }

    private boolean startsWith(byte[] data, byte[] prefix) {
        return data.length >= prefix.length && Arrays.equals(Arrays.copyOf(data, prefix.length), prefix);
    }

    private boolean looksLikeText(byte[] data) {
        int limit = Math.min(data.length, TEXT_SAMPLE_BYTES);
        for (int i = 0; i < limit; i++) {
            if (data[i] == 0) {
                return false;
            }
        }
        return true;
    }
}
