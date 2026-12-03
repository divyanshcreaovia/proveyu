package com.proveyu.exam.domain;

import com.proveyu.college.domain.CollegeEnums.MemberStatus;
import com.proveyu.college.domain.TenantEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/** An examination staff account's link to its college and its role (one college per account). */
@Entity
@Table(name = "campus_exam_members")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ExamMember extends TenantEntity {
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "user_id", columnDefinition = "CHAR(36)", nullable = false, updatable = false)
    private UUID userId;
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private ExamRole role;
    @Column(name = "designation")
    private String designation;
    /** Comma separated college_branches ids. Empty = not limited to a department. */
    @Column(name = "department_ids")
    private String departmentIds;
    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private MemberStatus status = MemberStatus.ACTIVE;
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "created_by", columnDefinition = "CHAR(36)")
    private UUID createdBy;
    @Column(name = "last_login_at")
    private Instant lastLoginAt;
}
