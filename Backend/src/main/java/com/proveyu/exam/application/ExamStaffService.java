package com.proveyu.exam.application;

import com.proveyu.auth.domain.Role;
import com.proveyu.auth.domain.User;
import com.proveyu.auth.infrastructure.UserRepository;
import com.proveyu.college.application.AuditService;
import com.proveyu.college.domain.CollegeEnums.MemberStatus;
import com.proveyu.college.security.CollegeContextResolver;
import com.proveyu.exam.domain.ExamMember;
import com.proveyu.exam.domain.ExamModel.*;
import com.proveyu.exam.domain.ExamRole;
import com.proveyu.exam.infrastructure.ExamMemberRepository;
import com.proveyu.exam.security.ExamContext;
import com.proveyu.shared.error.DomainException;
import com.proveyu.shared.security.UserBlockList;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * The staff of the examination department. The examination head adds people with a role (and the department for an HOD or teacher), and the
 * account is ready at once: the head gets a temporary password to hand over, and the person can change it with "Forgot password".
 */
@Service
@RequiredArgsConstructor
public class ExamStaffService {
    private static final String LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz", DIGITS = "23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ExamMemberRepository members;
    private final UserRepository users;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final UserBlockList blockList;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public List<StaffRow> list(ExamContext ctx) {
        ctx.require(ctx.role() == ExamRole.EXAM_HEAD || ctx.role() == ExamRole.EXAM_COORDINATOR || ctx.role() == ExamRole.DEAN, "Only the examination team and the dean can see the staff list");
        Map<UUID, String> depts = departmentNames(ctx.collegeId());
        return members.findByCollegeIdOrderByCreatedAtAsc(ctx.collegeId()).stream().map(m -> row(m, depts)).toList();
    }

    @Transactional
    public StaffCreated create(ExamContext ctx, CreateStaffRequest r) {
        ctx.require(ctx.role().canManageStaff(), "Only the examination head can add staff");
        String email = r.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) throw new DomainException("This e-mail already has an account on ProveYu", HttpStatus.CONFLICT, "EMAIL_EXISTS");
        List<UUID> depts = checkDepartments(ctx, r.role(), r.departmentIds());
        String password = temporaryPassword();
        User u = users.save(User.builder().email(email).fullName(r.fullName().trim()).passwordHash(passwordEncoder.encode(password))
                .role(Role.EXAM_STAFF).active(true).emailVerifiedAt(Instant.now()).build());
        ExamMember m = members.save(ExamMember.builder().collegeId(ctx.collegeId()).userId(u.getId()).role(r.role()).designation(blankToNull(r.designation()))
                .departmentIds(csv(depts)).status(MemberStatus.ACTIVE).createdBy(ctx.userId()).build());
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_STAFF_ADDED", "EXAM_STAFF", m.getId(),
                "Added " + u.getFullName() + " as " + r.role().label(), null);
        return new StaffCreated(row(m, departmentNames(ctx.collegeId())), password);
    }

    @Transactional
    public StaffRow update(ExamContext ctx, UUID memberId, UpdateStaffRequest r) {
        ctx.require(ctx.role().canManageStaff(), "Only the examination head can change roles");
        ExamMember m = own(ctx, memberId);
        if (m.getRole() == ExamRole.EXAM_HEAD && r.role() != ExamRole.EXAM_HEAD && activeHeads(ctx.collegeId()) <= 1) {
            throw new DomainException("A college needs at least one examination head. Make someone else head first.", HttpStatus.CONFLICT, "LAST_HEAD");
        }
        List<UUID> depts = checkDepartments(ctx, r.role(), r.departmentIds());
        boolean roleChanged = m.getRole() != r.role();
        m.setRole(r.role());
        m.setDesignation(blankToNull(r.designation()));
        m.setDepartmentIds(csv(depts));
        members.save(m);
        User u = users.findById(m.getUserId()).orElseThrow();
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_STAFF_UPDATED", "EXAM_STAFF", m.getId(),
                "Updated " + u.getFullName() + (roleChanged ? ": now " + r.role().label() : ""), null);
        return row(m, departmentNames(ctx.collegeId()));
    }

    /** Revoke (blocks sign-in and ends open sessions) or restore. Nobody can revoke themselves, and the last head cannot be revoked. */
    @Transactional
    public void setActive(ExamContext ctx, UUID memberId, boolean active) {
        ctx.require(ctx.role().canManageStaff(), "Only the examination head can remove or restore staff");
        ExamMember m = own(ctx, memberId);
        if (!active) {
            if (m.getUserId().equals(ctx.userId())) throw new DomainException("You cannot remove your own access", HttpStatus.CONFLICT, "SELF_REVOKE");
            if (m.getRole() == ExamRole.EXAM_HEAD && m.getStatus() == MemberStatus.ACTIVE && activeHeads(ctx.collegeId()) <= 1) {
                throw new DomainException("A college needs at least one examination head", HttpStatus.CONFLICT, "LAST_HEAD");
            }
        }
        User u = users.findById(m.getUserId()).orElseThrow();
        m.setStatus(active ? MemberStatus.ACTIVE : MemberStatus.REVOKED);
        members.save(m);
        u.setActive(active);
        users.save(u);
        if (active) blockList.unblock(u.getId()); else blockList.block(u.getId());
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), active ? "EXAM_STAFF_RESTORED" : "EXAM_STAFF_REVOKED", "EXAM_STAFF", m.getId(),
                (active ? "Restored " : "Removed ") + u.getFullName(), null);
    }

    @Transactional
    public StaffCreated resetPassword(ExamContext ctx, UUID memberId) {
        ctx.require(ctx.role().canManageStaff(), "Only the examination head can reset a password");
        ExamMember m = own(ctx, memberId);
        User u = users.findById(m.getUserId()).orElseThrow();
        String password = temporaryPassword();
        u.setPasswordHash(passwordEncoder.encode(password));
        users.save(u);
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_STAFF_PASSWORD_RESET", "EXAM_STAFF", m.getId(), "Reset the password of " + u.getFullName(), null);
        return new StaffCreated(row(m, departmentNames(ctx.collegeId())), password);
    }

    // ------------------------------------------------------------------ helpers
    private ExamMember own(ExamContext ctx, UUID memberId) {
        return members.findByIdAndCollegeId(memberId, ctx.collegeId())
                .orElseThrow(() -> new DomainException("Staff member not found", HttpStatus.NOT_FOUND, "NOT_FOUND"));
    }

    private long activeHeads(UUID collegeId) {
        return members.countByCollegeIdAndRoleAndStatus(collegeId, ExamRole.EXAM_HEAD, MemberStatus.ACTIVE);
    }

    /** A HOD needs a department; a teacher may have some; everyone else sees every department. Only this college's departments are accepted. */
    private List<UUID> checkDepartments(ExamContext ctx, ExamRole role, List<UUID> ids) {
        List<UUID> wanted = ids == null ? List.of() : ids.stream().distinct().toList();
        if (role == ExamRole.HOD && wanted.isEmpty()) throw new DomainException("Choose the department of the HOD", HttpStatus.BAD_REQUEST, "DEPARTMENT_REQUIRED");
        if (role != ExamRole.HOD && role != ExamRole.TEACHER) return List.of();
        Set<UUID> valid = departmentNames(ctx.collegeId()).keySet();
        if (!valid.containsAll(wanted)) throw new DomainException("A chosen department does not belong to this college", HttpStatus.BAD_REQUEST, "BAD_DEPARTMENT");
        return wanted;
    }

    Map<UUID, String> departmentNames(UUID collegeId) {
        Map<UUID, String> out = new LinkedHashMap<>();
        jdbc.query("select id, code, name from college_branches where college_id = ? order by code", rs -> {
            out.put(UUID.fromString(rs.getString(1)), rs.getString(2) + " · " + rs.getString(3));
        }, collegeId.toString());
        return out;
    }

    private StaffRow row(ExamMember m, Map<UUID, String> depts) {
        User u = users.findById(m.getUserId()).orElseThrow();
        List<UUID> ids = new ArrayList<>(CollegeContextResolver.parseScope(m.getDepartmentIds()));
        return new StaffRow(m.getId(), u.getId(), u.getFullName(), u.getEmail(), m.getRole(), m.getRole().label(), m.getDesignation(), ids,
                ids.stream().map(i -> depts.getOrDefault(i, "?")).toList(), m.getStatus().name(), m.getLastLoginAt(), m.getCreatedAt());
    }

    private static String csv(List<UUID> ids) {
        return ids.isEmpty() ? null : ids.stream().map(UUID::toString).collect(Collectors.joining(","));
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }

    /** 10 characters, easy to read out (no 0/O/1/l/I), always with letters and digits. */
    static String temporaryPassword() {
        char[] c = new char[10];
        for (int i = 0; i < c.length; i++) c[i] = (i % 3 == 2 ? DIGITS : LETTERS).charAt(RANDOM.nextInt((i % 3 == 2 ? DIGITS : LETTERS).length()));
        return new String(c);
    }
}
