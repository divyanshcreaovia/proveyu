package com.proveyu.exam.security;

import com.proveyu.exam.domain.ExamRole;
import com.proveyu.shared.error.DomainException;
import org.springframework.http.HttpStatus;

import java.util.Set;
import java.util.UUID;

/**
 * The signed-in examination staff member and their college. Resolved only from the database membership of the JWT subject, never from
 * the request, so every query in this module is scoped to {@link #collegeId()}.
 */
public record ExamContext(UUID collegeId, UUID userId, UUID memberId, ExamRole role, Set<UUID> departmentIds, String fullName, String email,
                          String designation, String collegeName) {

    public boolean sees(UUID departmentId) {
        return role.seesAllDepartments() || departmentIds.isEmpty() || (departmentId != null && departmentIds.contains(departmentId));
    }

    public void require(boolean allowed, String message) {
        if (!allowed) throw new DomainException(message, HttpStatus.FORBIDDEN, "EXAM_FORBIDDEN");
    }
}
