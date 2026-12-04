package com.techdocs.document.api;

import java.net.URI;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.techdocs.document.domain.DocumentEntity;
import com.techdocs.document.service.DocumentService;
import com.techdocs.document.service.SearchService;

/** API REST de documentos técnicos. */
@RestController
@RequestMapping("/api/v1/documents")
public class DocumentController {

    private static final String DEFAULT_PAGE = "0";
    private static final String DEFAULT_SIZE = "10";

    private final DocumentService documentService;
    private final SearchService searchService;

    public DocumentController(DocumentService documentService, SearchService searchService) {
        this.documentService = documentService;
        this.searchService = searchService;
    }

    /**
     * Recibe un documento con sus metadatos. Responde 202 de inmediato con el ID
     * de seguimiento y el estado PROCESANDO; la indexación ocurre en segundo plano.
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UploadResponse> upload(@RequestPart("file") MultipartFile file,
                                                 @RequestPart("metadata") @Valid DocumentMetadataRequest metadata) {
        DocumentEntity saved = documentService.upload(file, metadata.toDomain());
        return ResponseEntity.accepted()
                .location(URI.create("/api/v1/documents/" + saved.id()))
                .body(new UploadResponse(saved.id(), saved.status()));
    }

    /** Búsqueda de texto completo con paginación y resaltado. */
    @GetMapping("/search")
    public SearchResponse search(@RequestParam("q") String query,
                                 @RequestParam(defaultValue = DEFAULT_PAGE) int page,
                                 @RequestParam(defaultValue = DEFAULT_SIZE) int size) {
        return SearchResponse.from(searchService.search(query, page, size));
    }

    /** Lista paginada de documentos, del más reciente al más antiguo. */
    @GetMapping
    public PageResponse<DocumentSummaryResponse> list(@RequestParam(defaultValue = DEFAULT_PAGE) int page,
                                                      @RequestParam(defaultValue = DEFAULT_SIZE) int size) {
        Page<DocumentEntity> result = documentService.list(page, size);
        return new PageResponse<>(result.map(DocumentSummaryResponse::from).getContent(), result.getNumber(),
                result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    /** Detalle de un documento con metadatos y contenido. */
    @GetMapping("/{id}")
    public DocumentDetailResponse detail(@PathVariable String id) {
        return DocumentDetailResponse.from(documentService.getById(id));
    }
}
