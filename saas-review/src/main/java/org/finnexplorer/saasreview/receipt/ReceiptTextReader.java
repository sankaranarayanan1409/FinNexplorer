package org.finnexplorer.saasreview.receipt;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

/**
 * Turns an uploaded PDF or screenshot into text. Nothing is written to disk. The server needs the
 * {@code tesseract} program for screenshots.
 */
@Component
public class ReceiptTextReader {

    private static final int TIMEOUT_SECONDS = 30;

    // Receipts are one or two pages. This stops a huge PDF from tying up the server.
    private static final int MAX_PDF_PAGES = 3;

    public String read(byte[] file) {
        return isPdf(file) ? readPdf(file) : readImage(file);
    }

    private boolean isPdf(byte[] file) {
        return file.length >= 4 && new String(file, 0, 4, StandardCharsets.US_ASCII).equals("%PDF");
    }

    private String readPdf(byte[] file) {
        try (PDDocument document = Loader.loadPDF(file)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            stripper.setEndPage(MAX_PDF_PAGES);
            return stripper.getText(document);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the PDF", e);
        }
    }

    private String readImage(byte[] file) {
        try {
            Process tesseract =
                    new ProcessBuilder("tesseract", "stdin", "stdout")
                            .redirectError(ProcessBuilder.Redirect.DISCARD)
                            .start();
            // Read while waiting, so that a full pipe cannot stall tesseract.
            CompletableFuture<byte[]> output =
                    CompletableFuture.supplyAsync(() -> readAll(tesseract));
            try (OutputStream input = tesseract.getOutputStream()) {
                input.write(file);
            }
            if (!tesseract.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                tesseract.destroyForcibly();
                throw new IllegalStateException("Reading the image took too long");
            }
            if (tesseract.exitValue() != 0) {
                throw new IllegalStateException("Could not read the image");
            }
            return new String(output.join(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not run tesseract", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while reading the image", e);
        }
    }

    private byte[] readAll(Process process) {
        try {
            return process.getInputStream().readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
