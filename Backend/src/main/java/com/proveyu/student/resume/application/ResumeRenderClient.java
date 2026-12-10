package com.proveyu.student.resume.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proveyu.shared.error.DomainException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Turns the resume pages the browser drew into a PDF. The pages are rendered by a headless Chromium in the small resume-renderer service,
 * so the PDF is the same as the preview on screen and its text can be selected (which is what an ATS needs).
 */
@Slf4j
@Component
public class ResumeRenderClient {

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final ObjectMapper json;
    private final String url;
    /** How many requests may be at the renderer or waiting for it at once. More than this get "busy" quickly instead of piling up for 40 seconds. */
    private final Semaphore waiting = new Semaphore(24);

    public ResumeRenderClient(ObjectMapper json, @Value("${resume.renderer.url:http://127.0.0.1:3100}") String url) {
        this.json = json;
        this.url = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    public byte[] pdf(String html) {
        boolean got = false;
        try {
            got = waiting.tryAcquire(8, TimeUnit.SECONDS);
            if (!got) throw new DomainException("Many students are making PDFs right now. Please try again in a few seconds.", HttpStatus.SERVICE_UNAVAILABLE, "RESUME_RENDERER_BUSY");
            HttpRequest req = HttpRequest.newBuilder(URI.create(url + "/pdf")).timeout(Duration.ofSeconds(40))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of("html", html)))).build();
            HttpResponse<byte[]> res = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() != 200) {
                log.warn("Resume renderer answered {}", res.statusCode());
                throw unavailable();
            }
            return res.body();
        } catch (DomainException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable();
        } catch (Exception e) {
            log.warn("Resume renderer is not reachable: {}", e.toString());
            throw unavailable();
        } finally {
            if (got) waiting.release();
        }
    }

    /** True when the renderer answers; used by the ATS check, which can fall back to the resume data. */
    public boolean up() {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url + "/health")).timeout(Duration.ofSeconds(2)).GET().build();
            return http.send(req, HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
        } catch (Exception e) {
            return false;
        }
    }

    private static DomainException unavailable() {
        return new DomainException("PDF service is not available right now. Use \"Print / Save as PDF\" instead.", HttpStatus.SERVICE_UNAVAILABLE, "RESUME_RENDERER_DOWN");
    }
}
