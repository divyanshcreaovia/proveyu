package com.proveyu.exam.web;

import com.proveyu.college.domain.CollegeFile;
import com.proveyu.college.web.Downloads;
import com.proveyu.exam.application.ExamNoticeService;
import com.proveyu.exam.application.StudentExamService;
import com.proveyu.exam.domain.ExamModel.StudentNotice;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.proveyu.exam.application.StudentExamService.StudentExam;
import com.proveyu.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.UUID;

/** The student's Examinations tab: the papers of the published exam rounds given to them. The student role is checked in SecurityConfig. */
@Tag(name = "Student - Examinations")
@RestController
@RequestMapping("/api/v1/college/student")
@RequiredArgsConstructor
public class StudentExamController {
    private final StudentExamService service;
    private final ExamNoticeService notices;
    private final com.proveyu.exam.application.ExamHallTicketService hallTickets;

    @GetMapping("/exams")
    public ApiResponse<List<StudentExam>> list(Authentication auth) {
        return ApiResponse.success(service.list(UUID.fromString(auth.getName())), "OK");
    }

    /** The student's own hall ticket for one published exam round (the seat appears once the examination team has told the seats). */
    @GetMapping(value = "/exams/hall-ticket", produces = "application/pdf")
    public ResponseEntity<byte[]> hallTicket(Authentication auth, @RequestParam UUID cycleId, @RequestParam(required = false) String tz) {
        return ResponseEntity.ok().header("Content-Disposition", "attachment; filename=\"hall-ticket.pdf\"").contentType(org.springframework.http.MediaType.APPLICATION_PDF)
                .body(hallTickets.forStudent(UUID.fromString(auth.getName()), cycleId, tz));
    }

    @GetMapping("/exam-notices")
    public ApiResponse<List<StudentNotice>> notices(Authentication auth) {
        return ApiResponse.success(notices.forStudent(UUID.fromString(auth.getName())), "OK");
    }

    @PostMapping("/exam-notices/{id}/read")
    public ApiResponse<Void> read(Authentication auth, @PathVariable UUID id) {
        notices.markRead(UUID.fromString(auth.getName()), id);
        return ApiResponse.success(null, "OK");
    }

    @GetMapping("/exam-notices/{id}/files/{fileId}")
    public ResponseEntity<Resource> file(Authentication auth, @PathVariable UUID id, @PathVariable UUID fileId) {
        Object[] f = notices.studentFile(UUID.fromString(auth.getName()), id, fileId);
        return Downloads.inline((Resource) f[0], (CollegeFile) f[1]);
    }
}
