package com.proveyu.exam.web;

import com.proveyu.exam.application.ExamDutyService;
import com.proveyu.exam.application.ExamDutyService.*;
import com.proveyu.exam.application.ExamMessageService;
import com.proveyu.exam.application.ExamMessageService.*;
import com.proveyu.exam.security.ExamContext;
import com.proveyu.shared.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Duty of the people in the labs, and the messages between the examination staff. */
@RestController
@org.springframework.security.access.prepost.PreAuthorize("hasRole('EXAM_STAFF')")
@RequestMapping("/api/v1/exam")
@RequiredArgsConstructor
public class ExamTeamController {
    private final ExamDutyService duties;
    private final ExamMessageService messages;

    // ---- duty
    @GetMapping("/duties")
    public ApiResponse<List<DutyRow>> duties(ExamContext ctx, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to, @RequestParam(required = false) UUID labId) {
        return ApiResponse.success(duties.list(ctx, from, to, labId), "OK");
    }

    @PostMapping("/duties")
    public ResponseEntity<ApiResponse<List<DutyRow>>> assign(ExamContext ctx, @RequestBody AssignRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(duties.assign(ctx, r), "Duty given"));
    }

    @PostMapping("/duties/copy")
    public ApiResponse<CopyResult> copy(ExamContext ctx, @RequestBody CopyRequest r) {
        CopyResult c = duties.copy(ctx, r);
        return ApiResponse.success(c, c.copied() + " copied" + (c.skipped() > 0 ? ", " + c.skipped() + " skipped" : ""));
    }

    @DeleteMapping("/duties/{id}")
    public ApiResponse<Void> removeDuty(ExamContext ctx, @PathVariable UUID id) {
        duties.remove(ctx, id);
        return ApiResponse.success(null, "Duty removed");
    }

    @GetMapping("/duties/mine")
    public ApiResponse<List<MyDuty>> mine(ExamContext ctx) { return ApiResponse.success(duties.mine(ctx), "OK"); }

    @GetMapping("/duties/{id}/roll")
    public ApiResponse<Roll> roll(ExamContext ctx, @PathVariable UUID id) { return ApiResponse.success(duties.roll(ctx, id), "OK"); }

    @PostMapping("/duties/{id}/roll")
    public ApiResponse<Void> mark(ExamContext ctx, @PathVariable UUID id, @RequestBody MarkRequest r) {
        duties.mark(ctx, id, r);
        return ApiResponse.success(null, "Saved");
    }

    // ---- messages
    @GetMapping("/messages")
    public ApiResponse<List<Row>> inbox(ExamContext ctx, @RequestParam(defaultValue = "inbox") String box, @RequestParam(defaultValue = "false") boolean unread) {
        return ApiResponse.success(messages.inbox(ctx, box, unread), "OK");
    }

    @GetMapping("/messages/unread")
    public ApiResponse<Map<String, Long>> unread(ExamContext ctx) { return ApiResponse.success(Map.of("unread", messages.unread(ctx)), "OK"); }

    @GetMapping("/messages/people")
    public ApiResponse<List<Person>> people(ExamContext ctx) { return ApiResponse.success(messages.people(ctx), "OK"); }

    @GetMapping("/messages/thread/{id}")
    public ApiResponse<Talk> thread(ExamContext ctx, @PathVariable UUID id) { return ApiResponse.success(messages.thread(ctx, id), "OK"); }

    @PostMapping("/messages")
    public ResponseEntity<ApiResponse<Sent>> send(ExamContext ctx, @RequestBody SendRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(messages.send(ctx, r), "Sent"));
    }

    @PostMapping("/messages/{id}/reply")
    public ApiResponse<Sent> reply(ExamContext ctx, @PathVariable UUID id, @RequestBody Map<String, String> body) { return ApiResponse.success(messages.reply(ctx, id, body.get("body")), "Sent"); }

    @PostMapping("/messages/read-all")
    public ApiResponse<Void> readAll(ExamContext ctx) { messages.readAll(ctx); return ApiResponse.success(null, "OK"); }

    @PostMapping("/help")
    public ResponseEntity<ApiResponse<Sent>> help(ExamContext ctx, @RequestBody HelpRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(messages.help(ctx, r), "The examination head and coordinators have been told"));
    }

    @PostMapping("/papers/{paperId}/students/{studentId}/check")
    public ApiResponse<Sent> check(ExamContext ctx, @PathVariable UUID paperId, @PathVariable UUID studentId, @RequestBody(required = false) Map<String, String> body) {
        return ApiResponse.success(messages.askToCheck(ctx, paperId, studentId, body == null ? null : body.get("note")), "The invigilator has been asked to check");
    }
}
