package com.techdocs.document.service;

import java.io.IOException;
import java.io.UncheckedIOException;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.techdocs.config.AppProperties;
import com.techdocs.document.domain.DocumentEntity;
import com.techdocs.document.domain.DocumentMetadata;
import com.techdocs.document.domain.FileType;
import com.techdocs.document.repository.DocumentRepository;
import com.techdocs.shared.error.DocumentNotFoundException;
import com.techdocs.shared.error.InvalidRequestException;

/** Casos de uso de carga, consulta y listado de documentos. */
@Service
public class DocumentService {

    private final DocumentRepository repository;
    private final DocumentProcessor processor;
    private final UploadValidator validator;
    private final int maxPageSize;

    public DocumentService(DocumentRepository repository, DocumentProcessor processor,
                           UploadValidator validator, AppProperties properties) {
        this.repository = repository;
        this.processor = processor;
        this.validator = validator;
        this.maxPageSize = properties.search().maxPageSize();
    }

    /**
     * Registra el documento en estado PROCESANDO y lo encola para su indexación.
     * Responde de inmediato sin esperar el procesamiento.
     *
     * @param file archivo recibido
     * @param metadata metadatos validados
     * @return documento persistido en estado PROCESANDO
     */
    public DocumentEntity upload(MultipartFile file, DocumentMetadata metadata) {
        byte[] data = readBytes(file);
        FileType type = validator.validate(file, data);
        String fileName = validator.sanitizeFileName(file.getOriginalFilename());
        DocumentEntity saved = repository.save(DocumentEntity.processing(metadata, fileName, type, data.length));
        processor.process(saved.id(), type, data);
        return saved;
    }

    /**
     * Obtiene un documento por identificador.
     *
     * @param id identificador del documento
     * @return el documento
     */
    public DocumentEntity getById(String id) {
        return repository.findById(id).orElseThrow(() -> new DocumentNotFoundException(id));
    }

    /**
     * Lista documentos del más reciente al más antiguo.
     *
     * @param page número de página (base 0)
     * @param size tamaño de página
     * @return página de documentos
     */
    public Page<DocumentEntity> list(int page, int size) {
        if (page < 0 || size < 1) {
            throw new InvalidRequestException("Parámetros de paginación inválidos");
        }
        int boundedSize = Math.min(size, maxPageSize);
        return repository.findAll(PageRequest.of(page, boundedSize, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    private byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new UncheckedIOException("No se pudo leer el archivo recibido", ex);
        }
    }
}
