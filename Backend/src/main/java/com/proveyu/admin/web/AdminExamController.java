package com.proveyu.admin.web;

import com.proveyu.exam.application.AdminExamStaffService;
import com.proveyu.exam.domain.ExamModel.CreateExamHeadRequest;
import com.proveyu.exam.domain.ExamModel.ExamAccountRow;
import com.proveyu.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.proveyu.admin.web.AdminSupport.adminId;

@Tag(name = "Admin - Examination accounts")
@RestController
@RequestMapping("/api/v1/admin/exam-users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminExamController {
    private final AdminExamStaffService service;

    @GetMapping
    public ApiResponse<List<ExamAccountRow>> list() {
        return ApiResponse.success(service.list(), "OK");
    }

    @Operation(summary = "Turn the Campus Examination portal on for a college by creating its examination head. There is no sign-up.")
    @PostMapping
    public ResponseEntity<ApiResponse<ExamAccountRow>> create(Authentication auth, @Valid @RequestBody CreateExamHeadRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.createHead(adminId(auth), r), "Examination head created"));
    }

    @PostMapping("/{memberId}/revoke")
    public ApiResponse<Void> revoke(Authentication auth, @PathVariable UUID memberId) {
        service.setActive(adminId(auth), memberId, false);
        return ApiResponse.success(null, "Access revoked");
    }

    @PostMapping("/{memberId}/restore")
    public ApiResponse<Void> restore(Authentication auth, @PathVariable UUID memberId) {
        service.setActive(adminId(auth), memberId, true);
        return ApiResponse.success(null, "Access restored");
    }
}
