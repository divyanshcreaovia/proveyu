package com.proveyu.college.security;

import com.proveyu.college.domain.CollegeDrive;
import com.proveyu.shared.error.DomainException;
import org.springframework.http.HttpStatus;

import java.util.Arrays;
import java.util.UUID;

/**
 * Who may run a drive. Publishing, rounds, cancelling or inviting the company act on every student of the drive, so a
 * coordinator limited to some branches may do them only for a drive that is open to their branches alone. The TPO and
 * coordinators with all branches may manage any drive.
 */
public final class DriveAccess {

    private DriveAccess() {}

    public static boolean canManage(CollegeContext ctx, CollegeDrive drive) {
        if (ctx.branchScope().isEmpty()) return true;
        String branches = drive.getBranchIds();
        if (branches == null || branches.isBlank()) return false; // open to every branch
        return Arrays.stream(branches.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .allMatch(s -> ctx.canAccessBranch(UUID.fromString(s)));
    }

    public static void require(CollegeContext ctx, CollegeDrive drive) {
        if (!canManage(ctx, drive)) {
            throw new DomainException("This drive is open to branches outside your access. Choose only your branches under Eligibility, "
                    + "or ask the TPO to do this.", HttpStatus.FORBIDDEN, "BRANCH_SCOPE");
        }
    }

    public static void requireAllBranches(CollegeContext ctx, String action) {
        if (!ctx.branchScope().isEmpty()) {
            throw new DomainException(action + " affects the whole college. Ask the TPO or a coordinator with all branches.",
                    HttpStatus.FORBIDDEN, "BRANCH_SCOPE");
        }
    }
}
