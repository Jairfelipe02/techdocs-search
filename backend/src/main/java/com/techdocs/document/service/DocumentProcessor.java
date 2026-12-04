package com.techdocs.document.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.techdocs.config.AsyncConfig;
import com.techdocs.document.domain.DocumentEntity;
import com.techdocs.document.domain.FileType;
import com.techdocs.document.extract.TextExtractionException;
import com.techdocs.document.extract.TextExtractorRegistry;
import com.techdocs.document.repository.DocumentRepository;
import com.techdocs.realtime.DocumentStatusEvent;
import com.techdocs.realtime.SseHub;

/**
 * Procesa documentos en segundo plano: extrae el texto, lo guarda (lo que actualiza
 * el índice de texto de MongoDB) y notifica el resultado en tiempo real.
 */
@Service
public class DocumentProcessor {

    private static final String GENERIC_FAILURE = "Error inesperado al procesar el documento";

    private static final Logger log = LoggerFactory.getLogger(DocumentProcessor.class);

    private final DocumentRepository repository;
    private final TextExtractorRegistry extractors;
    private final SseHub hub;

    public DocumentProcessor(DocumentRepository repository, TextExtractorRegistry extractors, SseHub hub) {
        this.repository = repository;
        this.extractors = extractors;
        this.hub = hub;
    }

    /**
     * Procesa el documento de forma asíncrona.
     *
     * @param documentId identificador del documento en estado PROCESANDO
     * @param type tipo de archivo
     * @param data bytes del archivo
     */
    @Async(AsyncConfig.PROCESSING_EXECUTOR)
    public void process(String documentId, FileType type, byte[] data) {
        DocumentEntity current = repository.findById(documentId).orElse(null);
        if (current == null) {
            log.warn("Documento {} no existe al iniciar el procesamiento", documentId);
            return;
        }
        DocumentEntity result = extractAndIndex(current, type, data);
        DocumentEntity saved = repository.save(result);
        hub.publish(new DocumentStatusEvent(saved.id(), saved.status(), saved.errorMessage()));
        log.info("Documento {} finalizó con estado {}", saved.id(), saved.status());
    }

    private DocumentEntity extractAndIndex(DocumentEntity current, FileType type, byte[] data) {
        try {
            String text = extractors.extract(type, data);
            if (text.isBlank()) {
                return current.failed("El documento no contiene texto extraíble");
            }
            return current.indexed(text);
        } catch (TextExtractionException ex) {
            log.warn("Extracción fallida para {}: {}", current.id(), ex.getMessage());
            return current.failed(ex.getMessage());
        } catch (RuntimeException ex) {
            log.error("Fallo inesperado procesando {}", current.id(), ex);
            return current.failed(GENERIC_FAILURE);
        }
    }
}
