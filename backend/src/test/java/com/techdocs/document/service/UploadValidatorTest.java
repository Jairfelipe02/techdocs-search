package com.techdocs.document.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import com.techdocs.TestData;
import com.techdocs.document.domain.FileType;
import com.techdocs.shared.error.InvalidRequestException;

class UploadValidatorTest {

    private final UploadValidator validator = new UploadValidator(TestData.properties());

    private MockMultipartFile file(String name, byte[] data) {
        return new MockMultipartFile("file", name, "application/octet-stream", data);
    }

    @Test
    @DisplayName("Acepta un TXT válido")
    void validate_acceptsText() {
        byte[] data = "hola".getBytes(StandardCharsets.UTF_8);

        assertThat(validator.validate(file("a.txt", data), data)).isEqualTo(FileType.TXT);
    }

    @Test
    @DisplayName("Acepta un PDF con firma correcta")
    void validate_acceptsPdfSignature() {
        byte[] data = "%PDF-1.7 contenido".getBytes(StandardCharsets.UTF_8);

        assertThat(validator.validate(file("a.PDF", data), data)).isEqualTo(FileType.PDF);
    }

    @Test
    @DisplayName("Rechaza archivo vacío")
    void validate_rejectsEmpty() {
        byte[] data = new byte[0];

        assertThatThrownBy(() -> validator.validate(file("a.txt", data), data))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("vacío");
    }

    @Test
    @DisplayName("Rechaza extensiones no soportadas")
    void validate_rejectsUnsupportedExtension() {
        byte[] data = "x".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> validator.validate(file("a.exe", data), data))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("Formato no soportado");
    }

    @Test
    @DisplayName("Rechaza archivos que superan el tamaño máximo")
    void validate_rejectsTooLarge() {
        byte[] data = new byte[1024 * 1024 + 1];
        java.util.Arrays.fill(data, (byte) 'a');

        assertThatThrownBy(() -> validator.validate(file("a.txt", data), data))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("tamaño máximo");
    }

    @Test
    @DisplayName("Rechaza un PDF cuyo contenido no tiene firma PDF")
    void validate_rejectsFakePdf() {
        byte[] data = "no soy pdf".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> validator.validate(file("a.pdf", data), data))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("no corresponde");
    }

    @Test
    @DisplayName("Rechaza texto con bytes nulos (binario disfrazado)")
    void validate_rejectsBinaryAsText() {
        byte[] data = {'a', 0, 'b'};

        assertThatThrownBy(() -> validator.validate(file("a.md", data), data))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    @DisplayName("Sanitiza rutas y caracteres peligrosos del nombre")
    void sanitizeFileName_removesPathAndControlChars() {
        assertThat(validator.sanitizeFileName("..\\..\\etc/pass<wd>.txt")).isEqualTo("pass_wd_.txt");
        assertThat(validator.sanitizeFileName(null)).isEqualTo("documento");
        assertThat(validator.sanitizeFileName("   ")).isEqualTo("documento");
    }
}
