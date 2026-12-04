package com.techdocs.document.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import com.techdocs.config.AppProperties;

/**
 * Genera fragmentos con los términos buscados resaltados con {@code <mark>}.
 * El texto se escapa como HTML antes de insertar las marcas, de modo que el
 * contenido del documento nunca se interpreta como marcado.
 */
@Component
public class SnippetHighlighter {

    private static final Pattern QUERY_TOKEN = Pattern.compile("\"([^\"]+)\"|(-?[\\p{L}\\p{N}_]+)");
    private static final String ELLIPSIS = "…";
    private static final String MARK_OPEN = "<mark>";
    private static final String MARK_CLOSE = "</mark>";

    private final int snippetLength;
    private final int maxSnippets;

    public SnippetHighlighter(AppProperties properties) {
        this.snippetLength = properties.search().snippetLength();
        this.maxSnippets = properties.search().maxSnippets();
    }

    /**
     * Extrae los términos positivos de una consulta (frases entre comillas y palabras).
     * Los términos precedidos por "-" se excluyen porque no deben resaltarse.
     *
     * @param query consulta del usuario
     * @return términos a resaltar, de mayor a menor longitud
     */
    public List<String> extractTerms(String query) {
        List<String> terms = new ArrayList<>();
        Matcher matcher = QUERY_TOKEN.matcher(query);
        while (matcher.find()) {
            String phrase = matcher.group(1);
            String word = matcher.group(2);
            if (phrase != null) {
                terms.add(phrase.strip());
            } else if (!word.startsWith("-")) {
                terms.add(word);
            }
        }
        return terms.stream().distinct().sorted(Comparator.comparingInt(String::length).reversed()).toList();
    }

    /**
     * Devuelve hasta {@code maxSnippets} fragmentos del texto con los términos resaltados.
     *
     * @param text texto completo
     * @param terms términos a resaltar
     * @return fragmentos HTML seguros
     */
    public List<String> fragments(String text, List<String> terms) {
        Pattern pattern = compile(terms);
        if (text == null || pattern == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        Matcher matcher = pattern.matcher(text);
        int lastEnd = -1;
        while (result.size() < maxSnippets && matcher.find()) {
            if (matcher.start() < lastEnd) {
                continue;
            }
            int start = Math.max(0, matcher.start() - snippetLength / 2);
            int end = Math.min(text.length(), matcher.end() + snippetLength / 2);
            result.add(render(text, start, end, pattern));
            lastEnd = end;
        }
        return result;
    }

    /**
     * Resalta los términos dentro de un texto corto (por ejemplo el título).
     *
     * @param text texto a resaltar
     * @param terms términos a resaltar
     * @return texto HTML seguro con marcas
     */
    public String inline(String text, List<String> terms) {
        Pattern pattern = compile(terms);
        return pattern == null ? HtmlUtils.htmlEscape(text) : markMatches(text, pattern);
    }

    private String render(String text, int start, int end, Pattern pattern) {
        String window = text.substring(start, end).replaceAll("\\s+", " ").strip();
        String prefix = start > 0 ? ELLIPSIS : "";
        String suffix = end < text.length() ? ELLIPSIS : "";
        return prefix + markMatches(window, pattern) + suffix;
    }

    private String markMatches(String text, Pattern pattern) {
        StringBuilder out = new StringBuilder();
        Matcher matcher = pattern.matcher(text);
        int last = 0;
        while (matcher.find()) {
            out.append(HtmlUtils.htmlEscape(text.substring(last, matcher.start())));
            out.append(MARK_OPEN).append(HtmlUtils.htmlEscape(matcher.group())).append(MARK_CLOSE);
            last = matcher.end();
        }
        out.append(HtmlUtils.htmlEscape(text.substring(last)));
        return out.toString();
    }

    private Pattern compile(List<String> terms) {
        if (terms.isEmpty()) {
            return null;
        }
        String regex = terms.stream().map(Pattern::quote).collect(Collectors.joining("|"));
        return Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }
}
