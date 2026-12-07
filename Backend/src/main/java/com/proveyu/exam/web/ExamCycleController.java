package com.proveyu.exam.web;

import com.proveyu.exam.application.ExamCycleService;
import com.proveyu.student.prep.application.ExamService.ResultsOutcome;
import com.proveyu.student.prep.domain.PrepModel;
import org.springframework.http.HttpHeaders;
import com.proveyu.exam.domain.ExamModel.*;
import com.proveyu.exam.security.ExamContext;
import com.proveyu.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/** Campus Examination portal: exam rounds (cycles) and their papers. */
@Tag(name = "Examination portal - exam rounds")
@RestController
@RequestMapping("/api/v1/exam")
@PreAuthorize("hasRole('EXAM_STAFF')")
@RequiredArgsConstructor
public class ExamCycleController {
    private final ExamCycleService service;
    private final com.proveyu.exam.application.ExamPaperService papers;
    private final com.proveyu.exam.application.ExamLiveService liveBoard;

    @GetMapping("/cycles")
    public ApiResponse<List<CycleRow>> cycles(ExamContext ctx) {
        return ApiResponse.success(service.cycles(ctx), "OK");
    }

    @PostMapping("/cycles")
    public ResponseEntity<ApiResponse<CycleRow>> create(ExamContext ctx, @Valid @RequestBody CycleRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.createCycle(ctx, r), "Exam round created"));
    }

    @GetMapping("/cycles/{id}")
    public ApiResponse<CycleDetail> cycle(ExamContext ctx, @PathVariable UUID id) {
        return ApiResponse.success(service.cycle(ctx, id), "OK");
    }

    @PutMapping("/cycles/{id}")
    public ApiResponse<CycleRow> update(ExamContext ctx, @PathVariable UUID id, @Valid @RequestBody CycleRequest r) {
        return ApiResponse.success(service.updateCycle(ctx, id, r), "Saved");
    }

    @DeleteMapping("/cycles/{id}")
    public ApiResponse<Void> delete(ExamContext ctx, @PathVariable UUID id) {
        service.deleteCycle(ctx, id);
        return ApiResponse.success(null, "Exam round deleted");
    }

    @PostMapping("/cycles/{id}/papers")
    public ResponseEntity<ApiResponse<PaperView>> addPaper(ExamContext ctx, @PathVariable UUID id, @Valid @RequestBody PaperRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.addPaper(ctx, id, r), "Paper added"));
    }

    @GetMapping("/cycles/{id}/check")
    public ApiResponse<PublishCheck> check(ExamContext ctx, @PathVariable UUID id) {
        return ApiResponse.success(service.check(ctx, id), "OK");
    }

    @PostMapping("/cycles/{id}/publish")
    public ApiResponse<CycleDetail> publish(ExamContext ctx, @PathVariable UUID id) {
        return ApiResponse.success(service.publish(ctx, id), "Exam round published");
    }

    @PostMapping("/cycles/{id}/unpublish")
    public ApiResponse<CycleDetail> unpublish(ExamContext ctx, @PathVariable UUID id) {
        return ApiResponse.success(service.unpublish(ctx, id), "Exam round withdrawn");
    }

    @PostMapping("/papers/{id}/students")
    public ApiResponse<Long> addStudent(ExamContext ctx, @PathVariable UUID id, @Valid @RequestBody AddToPaperRequest r) {
        return ApiResponse.success(service.addStudentToPaper(ctx, id, r.studentId()), "Student added");
    }

    @DeleteMapping("/papers/{id}/students/{studentId}")
    public ApiResponse<Long> removeStudent(ExamContext ctx, @PathVariable UUID id, @PathVariable UUID studentId) {
        return ApiResponse.success(service.removeStudentFromPaper(ctx, id, studentId), "Student removed");
    }

    @PutMapping("/papers/{id}")
    public ApiResponse<PaperView> updatePaper(ExamContext ctx, @PathVariable UUID id, @Valid @RequestBody PaperRequest r) {
        return ApiResponse.success(service.updatePaper(ctx, id, r), "Saved");
    }

    @DeleteMapping("/papers/{id}")
    public ApiResponse<Void> deletePaper(ExamContext ctx, @PathVariable UUID id) {
        service.deletePaper(ctx, id);
        return ApiResponse.success(null, "Paper deleted");
    }

    @PostMapping(value = "/papers/{id}/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<PaperView> upload(ExamContext ctx, @PathVariable UUID id, @RequestPart("file") MultipartFile file) throws IOException {
        return ApiResponse.success(service.upload(ctx, id, file), "Paper uploaded");
    }

    @PostMapping("/papers/{id}/approve")
    public ApiResponse<PaperView> approve(ExamContext ctx, @PathVariable UUID id) {
        return ApiResponse.success(service.approve(ctx, id), "Paper approved");
    }

    @PostMapping("/papers/{id}/reject")
    public ApiResponse<PaperView> reject(ExamContext ctx, @PathVariable UUID id, @Valid @RequestBody RejectRequest r) {
        return ApiResponse.success(service.reject(ctx, id, r.note()), "Paper sent back");
    }

    // ------------------------------------------------------------------ exam day: monitor, marks, results
    /** Control-room board: counts, charts, attention list and (cells=true) one small cell per student. Head, coordinator, dean; an HOD sees the own department. */
    @GetMapping("/live/board")
    public ApiResponse<com.proveyu.exam.application.ExamLiveService.Board> liveBoard(ExamContext ctx, @RequestParam(defaultValue = "true") boolean cells) {
        ctx.require(com.proveyu.exam.application.ExamLiveService.allowed(ctx), "The live view is for the examination head, coordinator, dean and HOD");
        return ApiResponse.success(liveBoard.board(ctx, cells), "OK");
    }

    @GetMapping("/papers/{id}/monitor")
    public ApiResponse<PrepModel.ExamMonitor> monitor(ExamContext ctx, @PathVariable UUID id) {
        return ApiResponse.success(papers.monitor(ctx, id), "OK");
    }

    @PostMapping("/papers/{id}/attempts/{attemptId}/extend")
    public ApiResponse<PrepModel.MonitorRow> extend(ExamContext ctx, @PathVariable UUID id, @PathVariable UUID attemptId, @Valid @RequestBody ExtendRequest r) {
        return ApiResponse.success(papers.extend(ctx, id, attemptId, r.minutes()), r.minutes() + " minutes added");
    }

    @GetMapping("/papers/{id}/attempts/{attemptId}/proctor")
    public ApiResponse<PrepModel.ProctorLog> proctor(ExamContext ctx, @PathVariable UUID id, @PathVariable UUID attemptId) {
        return ApiResponse.success(papers.proctorLog(ctx, id, attemptId), "OK");
    }

    @GetMapping("/papers/{id}/attempts/{attemptId}/proctor/{eventId}/screenshot")
    public org.springframework.http.ResponseEntity<byte[]> proctorScreenshot(ExamContext ctx, @PathVariable UUID id, @PathVariable UUID attemptId, @PathVariable UUID eventId) {
        var s = papers.proctorScreenshot(ctx, id, attemptId, eventId);
        return org.springframework.http.ResponseEntity.ok().contentType(org.springframework.http.MediaType.parseMediaType(s.contentType()))
                .header(org.springframework.http.HttpHeaders.CACHE_CONTROL, "private, no-store").header("X-Content-Type-Options", "nosniff").body(s.bytes());
    }

    @GetMapping("/papers/{id}/attempts/{attemptId}/review")
    public ApiResponse<PrepModel.ReviewView> review(ExamContext ctx, @PathVariable UUID id, @PathVariable UUID attemptId) {
        return ApiResponse.success(papers.review(ctx, id, attemptId), "OK");
    }

    @PutMapping("/papers/{id}/attempts/{attemptId}/marks")
    public ApiResponse<PrepModel.ReviewView> mark(ExamContext ctx, @PathVariable UUID id, @PathVariable UUID attemptId, @Valid @RequestBody MarksRequest r) {
        return ApiResponse.success(papers.mark(ctx, id, attemptId, r.marks()), "Marks saved");
    }

    @PostMapping("/papers/{id}/lock")
    public ApiResponse<PaperResultRow> lock(ExamContext ctx, @PathVariable UUID id) {
        return ApiResponse.success(papers.lock(ctx, id), "Marks locked");
    }

    @PostMapping("/papers/{id}/unlock")
    public ApiResponse<PaperResultRow> unlock(ExamContext ctx, @PathVariable UUID id) {
        return ApiResponse.success(papers.unlock(ctx, id), "Marks reopened");
    }

    @GetMapping("/papers/{id}/export")
    public ResponseEntity<byte[]> export(ExamContext ctx, @PathVariable UUID id) {
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"marks-" + id + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8")).body(papers.export(ctx, id));
    }

    @GetMapping("/cycles/{id}/results")
    public ApiResponse<List<PaperResultRow>> results(ExamContext ctx, @PathVariable UUID id) {
        return ApiResponse.success(papers.results(ctx, id), "OK");
    }

    @PostMapping("/cycles/{id}/results")
    public ApiResponse<List<ResultsOutcome>> release(ExamContext ctx, @PathVariable UUID id, @RequestBody ReleaseRequest r) {
        List<ResultsOutcome> out = papers.release(ctx, id, r.paperIds(), r.release());
        long changed = out.stream().filter(ResultsOutcome::changed).count();
        return ApiResponse.success(out, changed == 0 ? "Nothing changed" : r.release() ? "Results released for " + changed + " paper" + (changed > 1 ? "s" : "") : "Results hidden for " + changed + " paper" + (changed > 1 ? "s" : ""));
    }
}
