package com.proveyu.student.resume.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.college.application.dto.StudentDtos.DocumentResponse;
import com.proveyu.college.security.CollegeAccess;
import com.proveyu.shared.response.ApiResponse;
import com.proveyu.student.resume.application.AtsScorer;
import com.proveyu.student.resume.application.ResumeService;
import com.proveyu.student.resume.application.ResumeService.Detail;
import com.proveyu.student.resume.application.ResumeService.Summary;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Resume builder of the student portal. Lives under /college/student so the existing CANDIDATE rule protects it. */
@Tag(name = "Student - Resume builder")
@RestController
@RequestMapping("/api/v1/college/student/resumes")
@PreAuthorize(CollegeAccess.STUDENT)
@RequiredArgsConstructor
public class ResumeController {

    private final ResumeService service;

    public record CreateRequest(@Size(max = 120) String title, @Size(max = 30) String templateKey, Boolean prefill, JsonNode data) {}

    public record SaveRequest(@Size(max = 120) String title, @Size(max = 30) String templateKey, JsonNode theme, JsonNode data) {}

    public record HtmlRequest(@NotBlank String html) {}

    public record AtsRequest(@Size(max = 8000) String jobDescription, String html) {}

    public record BulletAiRequest(@Size(max = 120) String role, @NotBlank @Size(max = 400) String text, @Size(max = 4000) String jobDescription) {}

    private static UUID uid(Authentication a) {
        return UUID.fromString(a.getName());
    }

    @GetMapping
    public ApiResponse<List<Summary>> list(Authentication a) {
        return ApiResponse.success(service.list(uid(a)));
    }

    @PostMapping
    public ApiResponse<Detail> create(Authentication a, @Valid @RequestBody CreateRequest r) {
        return ApiResponse.success(service.create(uid(a), r.title(), r.templateKey(), r.prefill() == null || r.prefill(), r.data()), "Resume created");
    }

    @GetMapping("/prefill")
    public ApiResponse<JsonNode> prefill(Authentication a) {
        return ApiResponse.success(service.prefill(uid(a)));
    }

    @GetMapping("/{id}")
    public ApiResponse<Detail> get(Authentication a, @PathVariable UUID id) {
        return ApiResponse.success(service.get(uid(a), id));
    }

    @PutMapping("/{id}")
    public ApiResponse<Detail> save(Authentication a, @PathVariable UUID id, @Valid @RequestBody SaveRequest r) {
        return ApiResponse.success(service.save(uid(a), id, r.title(), r.templateKey(), r.theme(), r.data()));
    }

    @PostMapping("/{id}/duplicate")
    public ApiResponse<Detail> duplicate(Authentication a, @PathVariable UUID id) {
        return ApiResponse.success(service.duplicate(uid(a), id), "Resume duplicated");
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(Authentication a, @PathVariable UUID id) {
        service.delete(uid(a), id);
        return ApiResponse.success(null, "Resume deleted");
    }

    @PostMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(Authentication a, @PathVariable UUID id, @Valid @RequestBody HtmlRequest r) {
        byte[] pdf = service.pdf(uid(a), id, r.html());
        String name = ResumeService.fileName(service.get(uid(a), id).title());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .contentType(MediaType.APPLICATION_PDF).body(pdf);
    }

    @PostMapping("/{id}/save-to-locker")
    public ApiResponse<DocumentResponse> saveToLocker(Authentication a, @PathVariable UUID id, @Valid @RequestBody HtmlRequest r) {
        return ApiResponse.success(service.saveToLocker(uid(a), id, r.html()), "Saved to your document locker");
    }

    @PostMapping("/{id}/ats")
    public ApiResponse<AtsScorer.Report> ats(Authentication a, @PathVariable UUID id, @Valid @RequestBody AtsRequest r) {
        return ApiResponse.success(service.ats(uid(a), id, r.jobDescription(), r.html()));
    }

    @PostMapping(value = "/ats-upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<AtsScorer.Report> atsUpload(@RequestPart("file") MultipartFile file, @RequestParam(required = false) String jobDescription) {
        return ApiResponse.success(service.atsUpload(file, jobDescription == null ? null : jobDescription.substring(0, Math.min(jobDescription.length(), 8000))));
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<JsonNode> importPdf(@RequestPart("file") MultipartFile file) {
        return ApiResponse.success(service.importPdf(file), "Imported. Please check every section.");
    }

    @PostMapping("/ai/bullet")
    public ApiResponse<Map<String, List<String>>> improveBullet(Authentication a, @Valid @RequestBody BulletAiRequest r) {
        return ApiResponse.success(Map.of("suggestions", service.improveBullet(uid(a), r.role(), r.text(), r.jobDescription())));
    }

    @PostMapping("/{id}/ai/summary")
    public ApiResponse<Map<String, String>> summary(Authentication a, @PathVariable UUID id) {
        return ApiResponse.success(Map.of("summary", service.writeSummary(uid(a), id)));
    }
}
