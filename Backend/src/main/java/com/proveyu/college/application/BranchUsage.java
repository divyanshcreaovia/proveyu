package com.proveyu.college.application;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Everything that still uses a branch (department) of a college, in words. A branch may be deleted only when this is empty. It is shared by the
 * placement portal (Settings, Branches) and the examination portal (Departments), which edit the same list: before, the placement portal checked only
 * the students, so a branch used by exam sections failed with a database error, and a branch named in a drive or a member's scope was left dangling.
 */
@Component
@RequiredArgsConstructor
public class BranchUsage {
    private final JdbcTemplate jdbc;

    public List<String> uses(UUID collegeId, UUID branchId) {
        String c = collegeId.toString(), b = branchId.toString(), like = "%" + b + "%";
        List<String> out = new ArrayList<>();
        add(out, "student", count("select count(*) from college_students where college_id = ? and branch_id = ? and deleted_at is null", c, b));
        add(out, "exam section", count("select count(*) from campus_exam_sections where college_id = ? and branch_id = ?", c, b));
        add(out, "exam subject", count("select count(*) from campus_exam_subjects where college_id = ? and branch_id = ?", c, b));
        add(out, "exam paper", count("select count(distinct a.paper_id) from campus_exam_paper_audience a join campus_exam_papers p on p.id = a.paper_id where p.college_id = ? and a.branch_id = ?", c, b));
        add(out, "exam notice", count("select count(distinct r.notice_id) from campus_exam_notice_rules r where r.branch_id = ?", b));
        add(out, "examination staff member", count("select count(*) from campus_exam_members where college_id = ? and department_ids like ?", c, like));
        add(out, "placement drive", count("select count(*) from college_drives where college_id = ? and branch_ids like ?", c, like));
        add(out, "placement test", count("select count(*) from prep_tests where branch_ids like ?", like));
        add(out, "placement team member", count("select count(*) from college_members where college_id = ? and branch_scope like ?", c, like));
        return out;
    }

    private static void add(List<String> out, String what, long n) {
        if (n > 0) out.add(n + " " + what + (n == 1 ? "" : "s"));
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }
}
