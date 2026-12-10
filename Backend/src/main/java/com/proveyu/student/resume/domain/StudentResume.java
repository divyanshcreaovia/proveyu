package com.proveyu.student.resume.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/** One resume of a student. {@code data} and {@code theme} are JSON documents the browser owns; the server only stores and reads them. */
@Entity
@Table(name = "student_resumes")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StudentResume {

    @Id
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(columnDefinition = "CHAR(36)")
    private UUID id;
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "user_id", columnDefinition = "CHAR(36)")
    private UUID userId;
    private String title;
    @Column(name = "template_key")
    private String templateKey;
    @Column(columnDefinition = "MEDIUMTEXT")
    private String theme;
    @Column(columnDefinition = "MEDIUMTEXT")
    private String data;
    @Column(name = "ats_score")
    private Integer atsScore;
    @Column(name = "ats_report", columnDefinition = "MEDIUMTEXT")
    private String atsReport;
    @Column(name = "ats_checked_at")
    private Instant atsCheckedAt;
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;
    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;
}
