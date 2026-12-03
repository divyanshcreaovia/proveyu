package com.proveyu.exam.application;

import com.proveyu.admin.application.AdminAuditService;
import com.proveyu.auth.domain.Role;
import com.proveyu.auth.domain.User;
import com.proveyu.auth.infrastructure.UserRepository;
import com.proveyu.college.domain.CollegeEnums.ApprovalStatus;
import com.proveyu.college.domain.CollegeEnums.MemberStatus;
import com.proveyu.college.domain.CollegeProfile;
import com.proveyu.college.infrastructure.CollegeProfileRepository;
import com.proveyu.exam.domain.ExamMember;
import com.proveyu.exam.domain.ExamModel.CreateExamHeadRequest;
import com.proveyu.exam.domain.ExamModel.ExamAccountRow;
import com.proveyu.exam.domain.ExamRole;
import com.proveyu.exam.infrastructure.ExamMemberRepository;
import com.proveyu.shared.error.DomainException;
import com.proveyu.shared.security.UserBlockList;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * The platform admin turns the Campus Examination portal on for a college by creating its examination head. There is no sign-up. The head then
 * adds the rest of the staff from the portal itself.
 */
@Service
@RequiredArgsConstructor
public class AdminExamStaffService {
    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final ExamMemberRepository members;
    private final CollegeProfileRepository colleges;
    private final PasswordEncoder passwordEncoder;
    private final UserBlockList blockList;
    private final AdminAuditService audit;

    @Transactional(readOnly = true)
    public List<ExamAccountRow> list() {
        return jdbc.query("""
                select u.id, m.id, u.full_name, u.email, m.role, m.designation, m.college_id, c.college_name, m.status, u.is_active, m.last_login_at, m.created_at
                  from campus_exam_members m join users u on u.id = m.user_id left join college_profiles c on c.college_id = m.college_id
                 order by c.college_name, field(m.role,'EXAM_HEAD','EXAM_COORDINATOR','DEAN','HOD','TEACHER'), u.full_name""",
                (rs, i) -> new ExamAccountRow(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)), rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6),
                        UUID.fromString(rs.getString(7)), rs.getString(8), rs.getString(9), rs.getBoolean(10),
                        rs.getTimestamp(11) == null ? null : rs.getTimestamp(11).toInstant(), rs.getTimestamp(12) == null ? null : rs.getTimestamp(12).toInstant()));
    }

    @Transactional
    public ExamAccountRow createHead(UUID adminId, CreateExamHeadRequest r) {
        CollegeProfile college = colleges.findById(r.collegeId()).orElseThrow(() -> new DomainException("College not found", HttpStatus.NOT_FOUND, "NOT_FOUND"));
        if (college.getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new DomainException("Only an approved college can get examination accounts", HttpStatus.BAD_REQUEST, "COLLEGE_NOT_APPROVED");
        }
        if (!r.password().matches(".*[A-Za-z].*") || !r.password().matches(".*\\d.*")) {
            throw new DomainException("The password needs at least 8 characters with a letter and a number", HttpStatus.BAD_REQUEST, "WEAK_PASSWORD");
        }
        String email = r.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) throw new DomainException("This e-mail already has an account", HttpStatus.CONFLICT, "EMAIL_EXISTS");
        User u = users.save(User.builder().email(email).fullName(r.fullName().trim()).passwordHash(passwordEncoder.encode(r.password()))
                .role(Role.EXAM_STAFF).active(true).emailVerifiedAt(Instant.now()).build());
        String designation = r.designation() == null || r.designation().isBlank() ? null : r.designation().trim();
        ExamMember m = members.save(ExamMember.builder().collegeId(college.getCollegeId()).userId(u.getId()).role(ExamRole.EXAM_HEAD).designation(designation)
                .status(MemberStatus.ACTIVE).createdBy(adminId).build());
        audit.log(adminId, "EXAM_HEAD_CREATED", "USER", u.getId().toString(), "Created examination head " + u.getFullName() + " (" + email + ") for " + college.getCollegeName());
        return new ExamAccountRow(u.getId(), m.getId(), u.getFullName(), email, ExamRole.EXAM_HEAD.name(), designation, college.getCollegeId(), college.getCollegeName(),
                MemberStatus.ACTIVE.name(), true, null, m.getCreatedAt() == null ? Instant.now() : m.getCreatedAt());
    }

    /** Revoke (blocks sign-in and ends open sessions) or restore any examination account. */
    @Transactional
    public void setActive(UUID adminId, UUID memberId, boolean active) {
        ExamMember m = members.findById(memberId).orElseThrow(() -> new DomainException("Examination account not found", HttpStatus.NOT_FOUND, "NOT_FOUND"));
        User u = users.findById(m.getUserId()).orElseThrow(() -> new DomainException("User not found", HttpStatus.NOT_FOUND, "NOT_FOUND"));
        m.setStatus(active ? MemberStatus.ACTIVE : MemberStatus.REVOKED);
        members.save(m);
        u.setActive(active);
        users.save(u);
        if (active) blockList.unblock(u.getId()); else blockList.block(u.getId());
        audit.log(adminId, active ? "EXAM_ACCOUNT_RESTORED" : "EXAM_ACCOUNT_REVOKED", "USER", u.getId().toString(),
                (active ? "Restored" : "Revoked") + " examination account " + u.getFullName() + " (" + u.getEmail() + ")");
    }
}
