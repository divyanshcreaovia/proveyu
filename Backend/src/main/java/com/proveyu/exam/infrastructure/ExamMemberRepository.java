package com.proveyu.exam.infrastructure;

import com.proveyu.exam.domain.ExamMember;
import com.proveyu.exam.domain.ExamRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExamMemberRepository extends JpaRepository<ExamMember, UUID> {
    Optional<ExamMember> findByUserId(UUID userId);
    List<ExamMember> findByCollegeIdOrderByCreatedAtAsc(UUID collegeId);
    Optional<ExamMember> findByIdAndCollegeId(UUID id, UUID collegeId);
    long countByCollegeIdAndRoleAndStatus(UUID collegeId, ExamRole role, com.proveyu.college.domain.CollegeEnums.MemberStatus status);
}
