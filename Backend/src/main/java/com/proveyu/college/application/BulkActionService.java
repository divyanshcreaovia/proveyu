package com.proveyu.college.application;

import com.proveyu.college.application.dto.DriveDtos.*;
import com.proveyu.college.application.dto.StudentDtos.StatusChangeRequest;
import com.proveyu.college.domain.CollegeEnums.SlotStatus;
import com.proveyu.college.security.CollegeContext;
import com.proveyu.shared.error.DomainException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Consumer;

/**
 * One action on many records. Each record goes through the same service call as the single action, in its own
 * transaction, so the same rules (branch scope, allowed status changes, notifications, audit) apply and one record
 * that cannot change does not stop the others; it is listed in {@code skipped} with the reason.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BulkActionService {

    public enum StudentAction { STATUS, DELETE, RESTORE }

    public enum SlotAction { REMIND, COMPLETED, NO_SHOW, CANCELLED }

    private final StudentService studentService;
    private final OfferService offerService;
    private final CampusInterviewService interviewService;
    private final EligibilityService eligibilityService;
    private final CollegeDirectory directory;

    public BulkResult students(CollegeContext ctx, List<UUID> ids, StudentAction action, StatusChangeRequest status) {
        if (action == StudentAction.STATUS && status == null) {
            throw new DomainException("Choose a status and give a reason", HttpStatus.BAD_REQUEST, "STATUS_REQUIRED");
        }
        return each(ids, id -> student(ctx.collegeId(), id), id -> {
            switch (action) {
                case STATUS -> studentService.changeStatus(ctx, id, status);
                case DELETE -> studentService.softDelete(ctx, id);
                case RESTORE -> studentService.restore(ctx, id);
            }
        });
    }

    public BulkResult offers(CollegeContext ctx, List<UUID> ids, OfferStatusRequest request) {
        return each(ids, id -> {
            try {
                return student(ctx.collegeId(), directory.offer(ctx.collegeId(), id).getStudentId());
            } catch (DomainException e) {
                return "Offer";
            }
        }, id -> offerService.changeStatus(ctx, id, request));
    }

    public BulkResult interviews(CollegeContext ctx, List<UUID> ids, SlotAction action, String reason) {
        return each(ids, id -> interviewService.studentLabel(ctx.collegeId(), id), id -> {
            interviewService.requireScheduled(ctx.collegeId(), id);
            if (action == SlotAction.REMIND) interviewService.remind(ctx, id);
            else interviewService.setStatus(ctx, id, SlotStatus.valueOf(action.name()), reason);
        });
    }

    public BulkResult overrides(CollegeContext ctx, UUID driveId, List<UUID> studentIds, OverrideRequest template) {
        directory.drive(ctx.collegeId(), driveId);
        return each(studentIds, id -> student(ctx.collegeId(), id),
                id -> eligibilityService.addOverride(ctx, driveId, new OverrideRequest(id, template.action(), template.reason())));
    }

    private String student(UUID collegeId, UUID id) {
        var s = directory.students(collegeId, List.of(id)).get(id);
        return s == null ? "Student" : s.getRollNumber();
    }

    private BulkResult each(List<UUID> ids, java.util.function.Function<UUID, String> label, Consumer<UUID> action) {
        int done = 0;
        List<String> skipped = new ArrayList<>();
        for (UUID id : new LinkedHashSet<>(ids)) {
            try {
                action.accept(id);
                done++;
            } catch (DomainException e) {
                skipped.add(label.apply(id) + ": " + e.getMessage());
            } catch (RuntimeException e) {
                log.error("[BULK] record {} failed", id, e);
                skipped.add(label.apply(id) + ": could not be changed, please try again");
            }
        }
        return new BulkResult(done, skipped);
    }
}
