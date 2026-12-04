package com.techdocs.document.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.techdocs.document.domain.DocumentEntity;
import com.techdocs.document.domain.DocumentStatus;
import com.techdocs.document.domain.FileType;
import com.techdocs.document.service.DocumentService;
import com.techdocs.document.service.SearchHit;
import com.techdocs.document.service.SearchPage;
import com.techdocs.document.service.SearchService;
import com.techdocs.realtime.SseHub;
import com.techdocs.security.ApiKeyService;
import com.techdocs.shared.error.DocumentNotFoundException;
import com.techdocs.shared.error.InvalidRequestException;

@WebMvcTest
@AutoConfigureMockMvc(addFilters = false)
class DocumentControllerTest {

    private static final String BASE = "/api/v1/documents";
    private static final String VALID_METADATA =
            "{\"title\":\"Guía\",\"author\":\"Ana\",\"category\":\"Arq\",\"tags\":[\"api\"],\"version\":\"1.0.0\"}";

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private DocumentService documentService;
    @MockitoBean
    private SearchService searchService;
    @MockitoBean
    private SseHub hub;
    @MockitoBean
    private ApiKeyService apiKeyService;

    private DocumentEntity entity(DocumentStatus status) {
        return new DocumentEntity("id-1", "Guía", "Ana", "Arq", List.of("api"), "1.0.0", "guia.md", FileType.MD, 10,
                status, null, "contenido", Instant.parse("2026-01-01T00:00:00Z"), null);
    }

    private MockMultipartFile file() {
        return new MockMultipartFile("file", "guia.md", "text/markdown", "hola".getBytes(StandardCharsets.UTF_8));
    }

    private MockMultipartFile metadata(String json) {
        return new MockMultipartFile("metadata", "", "application/json", json.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("POST con archivo y metadatos responde 202 con ID y estado PROCESANDO")
    void upload_returnsAccepted() throws Exception {
        when(documentService.upload(any(), any())).thenReturn(entity(DocumentStatus.PROCESANDO));

        mockMvc.perform(multipart(BASE).file(file()).file(metadata(VALID_METADATA)))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", BASE + "/id-1"))
                .andExpect(jsonPath("$.id").value("id-1"))
                .andExpect(jsonPath("$.status").value("PROCESANDO"));
    }

    @Test
    @DisplayName("Metadatos inválidos responden 400 con detalle por campo")
    void upload_rejectsInvalidMetadata() throws Exception {
        String invalid = "{\"title\":\"\",\"author\":\"Ana\",\"category\":\"Arq\",\"version\":\"1 0\"}";

        mockMvc.perform(multipart(BASE).file(file()).file(metadata(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.version").exists());
    }

    @Test
    @DisplayName("Sin archivo responde 400")
    void upload_requiresFile() throws Exception {
        mockMvc.perform(multipart(BASE).file(metadata(VALID_METADATA)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Un error de negocio al cargar responde 400 con su mensaje")
    void upload_businessErrorIsBadRequest() throws Exception {
        when(documentService.upload(any(), any())).thenThrow(new InvalidRequestException("Formato no soportado"));

        mockMvc.perform(multipart(BASE).file(file()).file(metadata(VALID_METADATA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Formato no soportado"));
    }

    @Test
    @DisplayName("GET por ID devuelve el detalle")
    void detail_returnsDocument() throws Exception {
        when(documentService.getById("id-1")).thenReturn(entity(DocumentStatus.INDEXADO));

        mockMvc.perform(get(BASE + "/id-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("contenido"))
                .andExpect(jsonPath("$.fileType").value("MD"))
                .andExpect(jsonPath("$.status").value("INDEXADO"));
    }

    @Test
    @DisplayName("GET de un ID inexistente responde 404")
    void detail_notFound() throws Exception {
        when(documentService.getById("x")).thenThrow(new DocumentNotFoundException("x"));

        mockMvc.perform(get(BASE + "/x")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Un error no controlado responde 500 genérico sin detalles internos")
    void unexpectedError_isGeneric() throws Exception {
        when(documentService.getById("x")).thenThrow(new IllegalStateException("secreto interno"));

        mockMvc.perform(get(BASE + "/x"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("Ocurrió un error inesperado"));
    }

    @Test
    @DisplayName("La búsqueda devuelve resultados paginados con resaltado y tiempo")
    void search_returnsHighlightedResults() throws Exception {
        SearchHit hit = new SearchHit(entity(DocumentStatus.INDEXADO), "<mark>Guía</mark>", List.of("…<mark>hola</mark>…"));
        when(searchService.search(eq("hola"), anyInt(), anyInt()))
                .thenReturn(new SearchPage(List.of(hit), 21, 0, 10, 12));

        mockMvc.perform(get(BASE + "/search").param("q", "hola"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tookMs").value(12))
                .andExpect(jsonPath("$.results.totalElements").value(21))
                .andExpect(jsonPath("$.results.totalPages").value(3))
                .andExpect(jsonPath("$.results.content[0].fragments[0]").value("…<mark>hola</mark>…"))
                .andExpect(jsonPath("$.results.content[0].document.id").value("id-1"));
    }

    @Test
    @DisplayName("La búsqueda sin parámetro q responde 400")
    void search_requiresQuery() throws Exception {
        mockMvc.perform(get(BASE + "/search")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("El listado devuelve la página solicitada")
    void list_returnsPage() throws Exception {
        when(documentService.list(0, 10)).thenReturn(
                new PageImpl<>(List.of(entity(DocumentStatus.INDEXADO)), PageRequest.of(0, 10), 1));

        mockMvc.perform(get(BASE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Guía"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }
}
