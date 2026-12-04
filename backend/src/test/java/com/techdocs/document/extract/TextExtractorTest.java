package com.techdocs.document.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.techdocs.TestData;
import com.techdocs.document.domain.FileType;

class TextExtractorTest {

    private final TextExtractorRegistry registry = new TextExtractorRegistry(
            List.of(new PlainTextExtractor(), new PdfTextExtractor(TestData.properties())), TestData.properties());

    @Test
    @DisplayName("Extrae y normaliza texto UTF-8")
    void plainText_normalizesLineBreaks() {
        byte[] data = "  línea 1\r\nlínea 2\u0000  ".getBytes(StandardCharsets.UTF_8);

        assertThat(registry.extract(FileType.MD, data)).isEqualTo("línea 1\nlínea 2");
    }

    @Test
    @DisplayName("Falla con texto que no es UTF-8 válido")
    void plainText_rejectsInvalidUtf8() {
        byte[] data = {(byte) 0xC3, (byte) 0x28};

        assertThatThrownBy(() -> registry.extract(FileType.TXT, data))
                .isInstanceOf(TextExtractionException.class).hasMessageContaining("UTF-8");
    }

    @Test
    @DisplayName("Extrae el texto de un PDF")
    void pdf_extractsText() throws IOException {
        assertThat(registry.extract(FileType.PDF, pdfWith("Arquitectura hexagonal"))).contains("Arquitectura hexagonal");
    }

    @Test
    @DisplayName("Falla con un PDF corrupto")
    void pdf_rejectsCorruptFile() {
        byte[] data = "%PDF-1.4 corrupto".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> registry.extract(FileType.PDF, data)).isInstanceOf(TextExtractionException.class);
    }

    @Test
    @DisplayName("Rechaza un PDF con más páginas que el máximo")
    void pdf_rejectsTooManyPages() throws IOException {
        byte[] data = pdfWithPages(6);

        assertThatThrownBy(() -> registry.extract(FileType.PDF, data))
                .isInstanceOf(TextExtractionException.class).hasMessageContaining("máximo de 5 páginas");
    }

    @Test
    @DisplayName("Rechaza texto que supera el máximo de caracteres")
    void registry_rejectsTooMuchText() {
        byte[] data = "a".repeat(1001).getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> registry.extract(FileType.TXT, data))
                .isInstanceOf(TextExtractionException.class).hasMessageContaining("máximo permitido");
    }

    @Test
    @DisplayName("Falla si no hay extractor para el tipo")
    void registry_failsWithoutExtractor() {
        TextExtractorRegistry empty = new TextExtractorRegistry(List.of(), TestData.properties());

        assertThatThrownBy(() -> empty.extract(FileType.TXT, new byte[] {1}))
                .isInstanceOf(TextExtractionException.class);
    }

    static byte[] pdfWithPages(int pages) throws IOException {
        try (PDDocument pdf = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int i = 0; i < pages; i++) {
                pdf.addPage(new PDPage());
            }
            pdf.save(out);
            return out.toByteArray();
        }
    }

    static byte[] pdfWith(String text) throws IOException {
        try (PDDocument pdf = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            pdf.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(pdf, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(50, 700);
                content.showText(text);
                content.endText();
            }
            pdf.save(out);
            return out.toByteArray();
        }
    }
}
