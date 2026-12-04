package com.techdocs.document.extract;

import java.io.IOException;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import com.techdocs.config.AppProperties;
import com.techdocs.document.domain.FileType;

/** Extrae texto de archivos PDF con Apache PDFBox, con un tope de páginas para evitar abusos. */
@Component
public class PdfTextExtractor implements TextExtractor {

    private final int maxPages;

    public PdfTextExtractor(AppProperties properties) {
        this.maxPages = properties.upload().maxPdfPages();
    }

    @Override
    public boolean supports(FileType type) {
        return type == FileType.PDF;
    }

    @Override
    public String extract(byte[] data) {
        try (PDDocument pdf = Loader.loadPDF(data)) {
            if (pdf.getNumberOfPages() > maxPages) {
                throw new TextExtractionException("El PDF supera el máximo de " + maxPages + " páginas");
            }
            return TextNormalizer.normalize(new PDFTextStripper().getText(pdf));
        } catch (IOException ex) {
            throw new TextExtractionException("No se pudo leer el PDF", ex);
        }
    }
}
