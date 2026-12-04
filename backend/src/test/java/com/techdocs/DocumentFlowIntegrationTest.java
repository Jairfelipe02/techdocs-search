package com.techdocs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcBuilderCustomizer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.techdocs.document.domain.DocumentEntity;
import com.techdocs.document.domain.DocumentMetadata;
import com.techdocs.document.domain.DocumentStatus;
import com.techdocs.document.domain.FileType;
import com.techdocs.document.repository.DocumentRepository;
import com.techdocs.realtime.DocumentStatusEvent;
import com.techdocs.realtime.SseHub;

/** Flujo completo contra un MongoDB real: carga, indexación asíncrona, evento y búsqueda. */
@SpringBootTest
@AutoConfigureMockMvc
class DocumentFlowIntegrationTest {

    /** Envía la API key en todas las peticiones, como lo haría un cliente programático. */
    @TestConfiguration
    static class ApiKeyHeaderConfig {

        @Bean
        MockMvcBuilderCustomizer apiKeyHeader() {
            return builder -> builder.defaultRequest(get("/").header("X-API-Key", TestData.API_KEY));
        }
    }

    private static final String BASE = "/api/v1/documents";
    private static final String SEARCH = BASE + "/search";
    private static final long MAX_SEARCH_MS = 1000;

    @DynamicPropertySource
    static void mongo(DynamicPropertyRegistry registry) {
        EmbeddedMongoSupport.register(registry);
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private DocumentRepository repository;
    @Autowired
    private ObjectMapper mapper;
    @MockitoSpyBean
    private SseHub hub;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    private MvcResult upload(String fileName, byte[] data, String title) throws Exception {
        String json = "{\"title\":\"" + title + "\",\"author\":\"Ana\",\"category\":\"Arquitectura\","
                + "\"tags\":[\"mensajeria\"],\"version\":\"1.0.0\"}";
        return mockMvc.perform(multipart(BASE)
                        .file(new MockMultipartFile("file", fileName, "text/plain", data))
                        .file(new MockMultipartFile("metadata", "", "application/json",
                                json.getBytes(StandardCharsets.UTF_8))))
                .andReturn();
    }

    private String idOf(MvcResult result) throws Exception {
        return mapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    private DocumentEntity indexed(String title, String content) {
        DocumentMetadata meta = new DocumentMetadata(title, "Ana", "Guias", List.of("general"), "1.0");
        return DocumentEntity.processing(meta, "doc.md", FileType.MD, content.length()).indexed(content);
    }

    @Test
    @DisplayName("Carga asíncrona: 202 PROCESANDO, luego INDEXADO con evento en tiempo real y búsqueda")
    void uploadIndexesNotifiesAndIsSearchable() throws Exception {
        byte[] data = "# Event Sourcing\nKafka permite reconstruir el estado desde eventos."
                .getBytes(StandardCharsets.UTF_8);

        MvcResult result = upload("event.md", data, "Guía de eventos");

        assertThat(result.getResponse().getStatus()).isEqualTo(202);
        JsonNode body = mapper.readTree(result.getResponse().getContentAsString());
        assertThat(body.get("status").asText()).isEqualTo("PROCESANDO");
        String id = body.get("id").asText();
        verify(hub, timeout(10_000)).publish(argThat((DocumentStatusEvent e) ->
                e.documentId().equals(id) && e.status() == DocumentStatus.INDEXADO));
        mockMvc.perform(get(SEARCH).param("q", "kafka"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results.totalElements").value(1))
                .andExpect(jsonPath("$.results.content[0].document.id").value(id))
                .andExpect(jsonPath("$.results.content[0].fragments[0]").value(org.hamcrest.Matchers.containsString("<mark>Kafka</mark>")));
        mockMvc.perform(get(BASE + "/" + id))
                .andExpect(jsonPath("$.status").value("INDEXADO"))
                .andExpect(jsonPath("$.content").value(org.hamcrest.Matchers.containsString("Event Sourcing")));
    }

    @Test
    @DisplayName("Un PDF corrupto termina en ERROR y emite el evento ERROR")
    void corruptPdfEndsInError() throws Exception {
        String id = idOf(upload("roto.pdf", "%PDF-1.4 roto".getBytes(StandardCharsets.UTF_8), "PDF roto"));

        verify(hub, timeout(10_000)).publish(argThat((DocumentStatusEvent e) ->
                e.documentId().equals(id) && e.status() == DocumentStatus.ERROR));
        mockMvc.perform(get(BASE + "/" + id)).andExpect(jsonPath("$.status").value("ERROR"));
        mockMvc.perform(get(SEARCH).param("q", "roto")).andExpect(jsonPath("$.results.totalElements").value(0));
    }

    @Test
    @DisplayName("Extensión no soportada responde 400")
    void unsupportedExtensionIsRejected() throws Exception {
        assertThat(upload("malware.exe", "x".getBytes(StandardCharsets.UTF_8), "Malo").getResponse().getStatus())
                .isEqualTo(400);
    }

    @Test
    @DisplayName("Los documentos en PROCESANDO no aparecen en la búsqueda")
    void processingDocumentsAreNotSearchable() throws Exception {
        DocumentMetadata meta = new DocumentMetadata("Pendiente zeppelin", "Ana", "Guias", List.of(), "1");
        repository.save(DocumentEntity.processing(meta, "p.txt", FileType.TXT, 5));

        mockMvc.perform(get(SEARCH).param("q", "zeppelin")).andExpect(jsonPath("$.results.totalElements").value(0));
    }

    @Test
    @DisplayName("Soporta frases exactas, exclusión de términos y búsqueda en metadatos")
    void phraseNegationAndMetadataSearch() throws Exception {
        repository.save(indexed("Guía A", "El patrón event sourcing registra cambios"));
        repository.save(indexed("Guía B", "El patrón event driven desacopla servicios"));

        mockMvc.perform(get(SEARCH).param("q", "\"event sourcing\""))
                .andExpect(jsonPath("$.results.totalElements").value(1))
                .andExpect(jsonPath("$.results.content[0].document.title").value("Guía A"));
        mockMvc.perform(get(SEARCH).param("q", "patrón -sourcing"))
                .andExpect(jsonPath("$.results.content[0].document.title").value("Guía B"));
        mockMvc.perform(get(SEARCH).param("q", "general"))
                .andExpect(jsonPath("$.results.totalElements").value(2));
    }

    @Test
    @DisplayName("Pagina los resultados y reporta total de páginas")
    void paginatesResults() throws Exception {
        List<DocumentEntity> docs = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            docs.add(indexed("Manual " + i, "contenido sobre observabilidad número " + i));
        }
        repository.saveAll(docs);

        mockMvc.perform(get(SEARCH).param("q", "observabilidad").param("page", "2").param("size", "10"))
                .andExpect(jsonPath("$.results.content.length()").value(5))
                .andExpect(jsonPath("$.results.totalElements").value(25))
                .andExpect(jsonPath("$.results.totalPages").value(3));
    }

    @Test
    @DisplayName("Consulta vacía o demasiado larga responde 400")
    void invalidQueriesAreRejected() throws Exception {
        mockMvc.perform(get(SEARCH).param("q", "   ")).andExpect(status().isBadRequest());
        mockMvc.perform(get(SEARCH).param("q", "a".repeat(201))).andExpect(status().isBadRequest());
        mockMvc.perform(get(SEARCH).param("q", "x").param("page", "-1")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Con 3000 documentos la búsqueda responde en menos de 1 segundo usando el índice de texto")
    void searchStaysUnderOneSecondWithLargeCorpus() throws Exception {
        seedCorpus(3000);

        long worstMs = 0;
        for (int i = 0; i < 5; i++) {
            Instant start = Instant.now();
            MvcResult res = mockMvc.perform(get(SEARCH).param("q", "kubernetes resiliencia")).andReturn();
            worstMs = Math.max(worstMs, Duration.between(start, Instant.now()).toMillis());
            assertThat(res.getResponse().getStatus()).isEqualTo(200);
        }
        assertThat(worstMs).as("peor tiempo de búsqueda (ms)").isLessThan(MAX_SEARCH_MS);
        await().atMost(Duration.ofSeconds(1)).untilAsserted(() -> assertThat(repository.count()).isEqualTo(3000));
    }

    private void seedCorpus(int total) {
        String[] vocabulary = {"servicio", "gateway", "latencia", "cache", "cluster", "despliegue", "contenedor",
                "seguridad", "token", "metricas", "indice", "consulta", "evento", "cola", "replica", "shard"};
        Random random = new Random(42);
        List<DocumentEntity> batch = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            StringBuilder text = new StringBuilder();
            for (int w = 0; w < 250; w++) {
                text.append(vocabulary[random.nextInt(vocabulary.length)]).append(' ');
            }
            if (i % 50 == 0) {
                text.append("kubernetes resiliencia");
            }
            batch.add(indexed("Documento técnico " + i, text.toString()));
        }
        repository.saveAll(batch);
    }
}
