package com.techdocs.document.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.techdocs.document.domain.DocumentEntity;
import com.techdocs.document.domain.DocumentStatus;
import com.techdocs.document.domain.FileType;
import com.techdocs.document.extract.TextExtractionException;
import com.techdocs.document.extract.TextExtractorRegistry;
import com.techdocs.document.repository.DocumentRepository;
import com.techdocs.realtime.DocumentStatusEvent;
import com.techdocs.realtime.SseHub;

@ExtendWith(MockitoExtension.class)
class DocumentProcessorTest {

    private static final String DOC_ID = "doc-1";
    private static final byte[] DATA = {1, 2, 3};

    @Mock
    private DocumentRepository repository;
    @Mock
    private TextExtractorRegistry extractors;
    @Mock
    private SseHub hub;

    private DocumentProcessor processor;
    private DocumentEntity pending;

    @BeforeEach
    void setUp() {
        processor = new DocumentProcessor(repository, extractors, hub);
        pending = new DocumentEntity(DOC_ID, "t", "a", "c", java.util.List.of(), "1", "f.txt", FileType.TXT, 3,
                DocumentStatus.PROCESANDO, null, null, java.time.Instant.now(), null);
        lenient().when(repository.save(any(DocumentEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("Indexa el documento y emite el evento INDEXADO")
    void process_indexesAndNotifies() {
        when(repository.findById(DOC_ID)).thenReturn(Optional.of(pending));
        when(extractors.extract(FileType.TXT, DATA)).thenReturn("contenido");

        processor.process(DOC_ID, FileType.TXT, DATA);

        ArgumentCaptor<DocumentStatusEvent> event = ArgumentCaptor.forClass(DocumentStatusEvent.class);
        verify(hub).publish(event.capture());
        assertThat(event.getValue().status()).isEqualTo(DocumentStatus.INDEXADO);
        assertThat(event.getValue().documentId()).isEqualTo(DOC_ID);
    }

    @Test
    @DisplayName("Marca ERROR con el motivo cuando falla la extracción")
    void process_marksErrorOnExtractionFailure() {
        when(repository.findById(DOC_ID)).thenReturn(Optional.of(pending));
        when(extractors.extract(FileType.TXT, DATA)).thenThrow(new TextExtractionException("PDF corrupto"));

        processor.process(DOC_ID, FileType.TXT, DATA);

        ArgumentCaptor<DocumentStatusEvent> event = ArgumentCaptor.forClass(DocumentStatusEvent.class);
        verify(hub).publish(event.capture());
        assertThat(event.getValue().status()).isEqualTo(DocumentStatus.ERROR);
        assertThat(event.getValue().errorMessage()).isEqualTo("PDF corrupto");
    }

    @Test
    @DisplayName("Un fallo inesperado produce ERROR con mensaje genérico")
    void process_genericMessageOnUnexpectedFailure() {
        when(repository.findById(DOC_ID)).thenReturn(Optional.of(pending));
        when(extractors.extract(FileType.TXT, DATA)).thenThrow(new IllegalStateException("detalle interno"));

        processor.process(DOC_ID, FileType.TXT, DATA);

        ArgumentCaptor<DocumentStatusEvent> event = ArgumentCaptor.forClass(DocumentStatusEvent.class);
        verify(hub).publish(event.capture());
        assertThat(event.getValue().errorMessage()).doesNotContain("detalle interno");
    }

    @Test
    @DisplayName("Un documento sin texto extraíble termina en ERROR")
    void process_blankTextIsError() {
        when(repository.findById(DOC_ID)).thenReturn(Optional.of(pending));
        when(extractors.extract(FileType.TXT, DATA)).thenReturn("   ");

        processor.process(DOC_ID, FileType.TXT, DATA);

        ArgumentCaptor<DocumentStatusEvent> event = ArgumentCaptor.forClass(DocumentStatusEvent.class);
        verify(hub).publish(event.capture());
        assertThat(event.getValue().status()).isEqualTo(DocumentStatus.ERROR);
    }

    @Test
    @DisplayName("Si el documento no existe no guarda ni notifica")
    void process_ignoresMissingDocument() {
        when(repository.findById(DOC_ID)).thenReturn(Optional.empty());

        processor.process(DOC_ID, FileType.TXT, DATA);

        verify(repository, never()).save(any());
        verify(hub, never()).publish(any());
    }
}
