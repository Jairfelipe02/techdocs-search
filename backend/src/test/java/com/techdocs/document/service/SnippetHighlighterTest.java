package com.techdocs.document.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.techdocs.TestData;

class SnippetHighlighterTest {

    private final SnippetHighlighter highlighter = new SnippetHighlighter(TestData.properties());

    @Test
    @DisplayName("Extrae palabras y frases y descarta términos negados")
    void extractTerms_ignoresNegatedTerms() {
        List<String> terms = highlighter.extractTerms("kafka \"event sourcing\" -redis");

        assertThat(terms).containsExactly("event sourcing", "kafka");
    }

    @Test
    @DisplayName("Resalta coincidencias sin distinguir mayúsculas")
    void fragments_marksMatchesCaseInsensitive() {
        List<String> fragments = highlighter.fragments("Guía de Kafka para equipos", List.of("kafka"));

        assertThat(fragments).hasSize(1);
        assertThat(fragments.get(0)).contains("<mark>Kafka</mark>");
    }

    @Test
    @DisplayName("Escapa HTML del contenido para evitar XSS")
    void fragments_escapesHtml() {
        List<String> fragments = highlighter.fragments("<script>alert(1)</script> kafka", List.of("kafka"));

        assertThat(fragments.get(0)).doesNotContain("<script>").contains("&lt;script&gt;");
    }

    @Test
    @DisplayName("Limita la cantidad de fragmentos y agrega puntos suspensivos")
    void fragments_limitsCountAndAddsEllipsis() {
        String text = ("relleno ".repeat(80) + "kafka ").repeat(6);

        List<String> fragments = highlighter.fragments(text, List.of("kafka"));

        assertThat(fragments).hasSize(3);
        assertThat(fragments.get(1)).startsWith("…").endsWith("…");
    }

    @Test
    @DisplayName("Sin términos o sin texto devuelve lista vacía")
    void fragments_emptyWhenNothingToHighlight() {
        assertThat(highlighter.fragments("texto", List.of())).isEmpty();
        assertThat(highlighter.fragments(null, List.of("kafka"))).isEmpty();
    }

    @Test
    @DisplayName("Resalta el título en línea y escapa caracteres especiales")
    void inline_highlightsAndEscapes() {
        assertThat(highlighter.inline("Kafka & <b>Redis</b>", List.of("kafka")))
                .isEqualTo("<mark>Kafka</mark> &amp; &lt;b&gt;Redis&lt;/b&gt;");
        assertThat(highlighter.inline("A & B", List.of())).isEqualTo("A &amp; B");
    }
}
