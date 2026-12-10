package com.proveyu.student.resume.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StudentResumeRepository extends JpaRepository<StudentResume, UUID> {
    List<StudentResume> findAllByUserIdOrderByUpdatedAtDesc(UUID userId);

    Optional<StudentResume> findByIdAndUserId(UUID id, UUID userId);

    long countByUserId(UUID userId);
}
