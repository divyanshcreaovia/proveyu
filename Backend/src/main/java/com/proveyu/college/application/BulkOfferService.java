package com.proveyu.college.application;

import com.proveyu.college.application.dto.DriveDtos.BulkOfferRequest;
import com.proveyu.college.application.dto.DriveDtos.BulkOfferResult;
import com.proveyu.college.application.dto.DriveDtos.OfferRequest;
import com.proveyu.college.domain.CollegeDrive;
import com.proveyu.college.domain.CollegeStudent;
import com.proveyu.college.security.CollegeContext;
import com.proveyu.shared.error.DomainException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

/**
 * Offers for many students of a drive. Deliberately not transactional: each offer goes through {@link OfferService#create} in its own
 * transaction, so every rule (branch scope, policy, duplicates, notification, e-mail, audit) is the same as for a single offer and a
 * refusal for one student does not undo the others.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BulkOfferService {

    private final OfferService offerService;
    private final StudentService studentService;
    private final CollegeDirectory directory;

    public BulkOfferResult create(CollegeContext ctx, BulkOfferRequest r) {
        CollegeDrive drive = directory.drive(ctx.collegeId(), r.driveId());
        int created = 0;
        List<String> errors = new ArrayList<>();
        for (UUID studentId : new LinkedHashSet<>(r.studentIds())) {
            String who = "Student " + studentId;
            try {
                CollegeStudent s = studentService.scoped(ctx, studentId);
                who = s.getRollNumber() + " " + CollegeDirectory.fullName(s);
                offerService.create(ctx, new OfferRequest(studentId, drive.getId(), drive.getCompanyId(), r.roleTitle().trim(), r.ctcLpa(),
                        r.ctcBreakup(), r.offerDate(), r.joiningDate(), r.remarks(), false, null));
                created++;
            } catch (DomainException e) {
                // the single-offer form's hint about ticking a box does not apply here
                errors.add(who + ": " + e.getMessage().replace(". Tick 'override policy' and give a reason to proceed.", ""));
            } catch (RuntimeException e) {
                log.error("[BULK OFFER] drive {} student {} failed", drive.getId(), studentId, e);
                errors.add(who + ": could not be recorded, please try again");
            }
        }
        return new BulkOfferResult(created, errors);
    }
}
