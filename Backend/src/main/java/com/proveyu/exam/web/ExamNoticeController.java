package com.proveyu.exam.web;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proveyu.college.domain.CollegeFile;
import com.proveyu.college.web.Downloads;
import com.proveyu.exam.application.ExamNoticeService;
import com.proveyu.exam.application.ExamSeatingService;
import com.proveyu.exam.domain.ExamModel.*;
import com.proveyu.exam.security.ExamContext;
import com.proveyu.shared.error.DomainException;
import com.proveyu.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/** Campus Examination portal: notices to students (with files), labs and the seating of a paper. */
@Tag(name = "Examination portal - notices and seating")
@RestController
@RequestMapping("/api/v1/exam")
@PreAuthorize("hasRole('EXAM_STAFF')")
@RequiredArgsConstructor
public class ExamNoticeController {
    private final ExamNoticeService notices;
    private final ExamSeatingService seating;
    private final ObjectMapper json;

    // ---- notices
    @GetMapping("/notices")
    public ApiResponse<List<NoticeRow>> list(ExamContext ctx) {
        return ApiResponse.success(notices.list(ctx), "OK");
    }

    /** title, body, scope (ALL / CYCLE / PAPER / RULES), cycleId or paperId, rules (JSON, for RULES) and up to 4 files. */
    @PostMapping(value = "/notices", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<NoticeRow>> send(ExamContext ctx, @RequestParam String title, @RequestParam String body, @RequestParam NoticeScope scope,
                                                       @RequestParam(required = false) UUID cycleId, @RequestParam(required = false) UUID paperId,
                                                       @RequestParam(required = false) String rules, @RequestPart(value = "files", required = false) List<MultipartFile> files) throws Exception {
        List<AudienceRule> parsed = List.of();
        if (rules != null && !rules.isBlank()) {
            try {
                parsed = json.readValue(rules, new TypeReference<List<AudienceRule>>() {});
            } catch (Exception e) {
                throw new DomainException("The audience could not be read", HttpStatus.BAD_REQUEST, "BAD_AUDIENCE");
            }
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(notices.send(ctx, title, body, scope, cycleId, paperId, parsed, files), "Notice sent"));
    }

    @DeleteMapping("/notices/{id}")
    public ApiResponse<Void> delete(ExamContext ctx, @PathVariable UUID id) {
        notices.delete(ctx, id);
        return ApiResponse.success(null, "Notice deleted");
    }

    @GetMapping("/notices/{id}/files/{fileId}")
    public ResponseEntity<Resource> file(ExamContext ctx, @PathVariable UUID id, @PathVariable UUID fileId) {
        Object[] f = notices.staffFile(ctx, id, fileId);
        return Downloads.inline((Resource) f[0], (CollegeFile) f[1]);
    }

    // ---- labs
    @GetMapping("/labs")
    public ApiResponse<List<LabView>> labs(ExamContext ctx) {
        return ApiResponse.success(seating.labs(ctx), "OK");
    }

    @PostMapping("/labs")
    public ResponseEntity<ApiResponse<LabView>> createLab(ExamContext ctx, @Valid @RequestBody LabRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(seating.createLab(ctx, r), "Lab added"));
    }

    @PutMapping("/labs/{id}")
    public ApiResponse<LabView> updateLab(ExamContext ctx, @PathVariable UUID id, @Valid @RequestBody LabRequest r) {
        return ApiResponse.success(seating.updateLab(ctx, id, r), "Saved");
    }

    @DeleteMapping("/labs/{id}")
    public ApiResponse<Void> deleteLab(ExamContext ctx, @PathVariable UUID id) {
        seating.deleteLab(ctx, id);
        return ApiResponse.success(null, "Lab deleted");
    }

    // ---- seating of a paper
    @GetMapping("/papers/{id}/seating")
    public ApiResponse<SeatingView> seatingOf(ExamContext ctx, @PathVariable UUID id) {
        return ApiResponse.success(seating.seating(ctx, id), "OK");
    }

    @PostMapping("/papers/{id}/seating/arrange")
    public ApiResponse<SeatingView> arrange(ExamContext ctx, @PathVariable UUID id, @Valid @RequestBody AutoSeatRequest r) {
        return ApiResponse.success(seating.arrange(ctx, id, r.labIds(), r.reshuffle()), "Seats arranged");
    }

    @PostMapping("/papers/{id}/seating/send")
    public ApiResponse<SeatingView> sendSeats(ExamContext ctx, @PathVariable UUID id) {
        return ApiResponse.success(seating.send(ctx, id), "Seats sent to the students");
    }

    @DeleteMapping("/papers/{id}/seating")
    public ApiResponse<SeatingView> clearSeats(ExamContext ctx, @PathVariable UUID id) {
        return ApiResponse.success(seating.clear(ctx, id), "Seating cleared");
    }

    @GetMapping("/papers/{id}/seating/export")
    public ResponseEntity<byte[]> exportSeats(ExamContext ctx, @PathVariable UUID id) {
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"seating-" + id + ".csv\"").contentType(MediaType.parseMediaType("text/csv; charset=UTF-8")).body(seating.export(ctx, id));
    }
}
