package com.proveyu.student.resume.application;

import com.proveyu.shared.error.DomainException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.HttpStatus;

import java.io.IOException;

/** Reads the text of a PDF in the order it was written into the file, which is the order most ATS parsers see. */
public final class PdfText {

    private PdfText() {}

    public record Extracted(String text, int pages) {}

    /** The text as it looks on the page (a date written at the right of a title stays on the title's line); used to import a resume. */
    public static String readVisual(byte[] pdf) {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            tooLong(doc);
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(doc);
        } catch (DomainException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new DomainException("This file is not a readable PDF", HttpStatus.BAD_REQUEST, "RESUME_PDF_UNREADABLE");
        }
    }

    /** A resume is a few pages; a PDF of hundreds would only cost CPU. */
    private static void tooLong(PDDocument doc) {
        if (doc.getNumberOfPages() > 15) throw new DomainException("This PDF has too many pages for a resume (up to 15)", HttpStatus.BAD_REQUEST, "RESUME_PDF_TOO_LONG");
    }

    public static Extracted read(byte[] pdf) {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            tooLong(doc);
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(false);
            return new Extracted(stripper.getText(doc), doc.getNumberOfPages());
        } catch (DomainException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new DomainException("This file is not a readable PDF", HttpStatus.BAD_REQUEST, "RESUME_PDF_UNREADABLE");
        }
    }
}
