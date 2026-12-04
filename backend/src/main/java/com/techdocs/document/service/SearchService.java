package com.techdocs.document.service;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.TextCriteria;
import org.springframework.data.mongodb.core.query.TextQuery;
import org.springframework.stereotype.Service;

import com.techdocs.config.AppProperties;
import com.techdocs.document.domain.DocumentEntity;
import com.techdocs.document.domain.DocumentStatus;
import com.techdocs.shared.error.InvalidRequestException;

/**
 * Búsqueda de texto completo sobre el índice de texto de MongoDB ({@code $text}).
 * No usa LIKE ni expresiones regulares en la consulta: ordena por relevancia
 * (textScore) y solo resalta fragmentos en la página devuelta.
 */
@Service
public class SearchService {

    static final int MAX_QUERY_LENGTH = 200;

    private static final String STATUS_FIELD = "status";

    private final MongoTemplate mongoTemplate;
    private final SnippetHighlighter highlighter;
    private final int maxPageSize;

    public SearchService(MongoTemplate mongoTemplate, SnippetHighlighter highlighter, AppProperties properties) {
        this.mongoTemplate = mongoTemplate;
        this.highlighter = highlighter;
        this.maxPageSize = properties.search().maxPageSize();
    }

    /**
     * Busca documentos indexados por términos o frases ("entre comillas").
     *
     * @param query texto de búsqueda
     * @param page número de página (base 0)
     * @param size resultados por página
     * @return página de resultados con fragmentos resaltados
     */
    public SearchPage search(String query, int page, int size) {
        String normalized = validateQuery(query);
        if (page < 0 || size < 1) {
            throw new InvalidRequestException("Parámetros de paginación inválidos");
        }
        int boundedSize = Math.min(size, maxPageSize);
        long started = System.nanoTime();
        TextCriteria criteria = TextCriteria.forDefaultLanguage().matching(normalized);
        List<DocumentEntity> documents = fetchPage(criteria, page, boundedSize);
        long total = count(criteria);
        List<SearchHit> hits = toHits(documents, normalized);
        long tookMs = (System.nanoTime() - started) / 1_000_000;
        return new SearchPage(hits, total, page, boundedSize, tookMs);
    }

    private List<DocumentEntity> fetchPage(TextCriteria criteria, int page, int size) {
        TextQuery query = TextQuery.queryText(criteria).sortByScore();
        query.addCriteria(Criteria.where(STATUS_FIELD).is(DocumentStatus.INDEXADO));
        query.with(PageRequest.of(page, size));
        return mongoTemplate.find(query, DocumentEntity.class);
    }

    private long count(TextCriteria criteria) {
        TextQuery query = TextQuery.queryText(criteria);
        query.addCriteria(Criteria.where(STATUS_FIELD).is(DocumentStatus.INDEXADO));
        return mongoTemplate.count(query, DocumentEntity.class);
    }

    private List<SearchHit> toHits(List<DocumentEntity> documents, String query) {
        List<String> terms = highlighter.extractTerms(query);
        return documents.stream()
                .map(doc -> new SearchHit(doc, highlighter.inline(doc.title(), terms),
                        highlighter.fragments(doc.content(), terms)))
                .toList();
    }

    private String validateQuery(String query) {
        String normalized = query == null ? "" : query.strip();
        if (normalized.isEmpty()) {
            throw new InvalidRequestException("El término de búsqueda es obligatorio");
        }
        if (normalized.length() > MAX_QUERY_LENGTH) {
            throw new InvalidRequestException("El término de búsqueda supera " + MAX_QUERY_LENGTH + " caracteres");
        }
        return normalized;
    }
}
