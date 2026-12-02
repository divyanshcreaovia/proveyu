package com.proveyu.college.application;

import com.proveyu.college.security.CollegeContext;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** What is waiting for the placement cell today, and how far the first-time set-up has got. Counts follow branch scope. */
@Service
@RequiredArgsConstructor
public class TodoService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    /** Where the work is: one drive, student or company, with a link that opens exactly that. */
    public record Place(String name, long count, String link) {}

    /** places holds the busiest ones; morePlaces says how many others there are. */
    public record Item(String key, String label, long count, String link, List<Place> places, int morePlaces) {}

    private static final int PLACES_SHOWN = 50; // the card scrolls; beyond this it links to the full list

    public record Step(String key, String label, boolean done, String link, boolean adminOnly) {}

    public record Todo(List<Item> items, List<Step> setup) {}

    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public Todo todo(CollegeContext ctx) {
        String college = ctx.collegeId().toString();
        Instant now = Instant.now();
        LocalDate today = LocalDate.now(IST);
        Instant dayStart = today.atStartOfDay(IST).toInstant();
        List<Item> items = new ArrayList<>();

        String interviews = """
                select d.id, d.title, count(*) from college_interview_slots i join college_applications a on a.id = i.application_id
                join college_students s on s.id = a.student_id join college_drives d on d.id = i.drive_id
                where i.college_id = ? and d.deleted_at is null and i.status = 'SCHEDULED' and %s""";
        add(items, "interviewsToday", "Interviews today", "/college/interviews", "/college/drives/%s?show=Interviews",
                grouped(ctx, interviews.formatted("i.starts_at >= ? and i.starts_at < ?"), true, college, utc(dayStart), utc(dayStart.plus(1, ChronoUnit.DAYS))));
        add(items, "interviewsToClose", "Past interviews not marked completed / no-show", "/college/interviews", "/college/drives/%s?show=Interviews",
                grouped(ctx, interviews.formatted("i.ends_at < ?"), true, college, utc(now)));
        add(items, "resultsPending", "Round results still to be entered", "/college/drives", "/college/drives/%s?show=Rounds", grouped(ctx, """
                select d.id, d.title, count(*) from college_round_results r join college_drive_rounds rd on rd.id = r.round_id
                join college_applications a on a.id = r.application_id join college_students s on s.id = a.student_id
                join college_drives d on d.id = a.drive_id
                where r.college_id = ? and d.deleted_at is null and d.status in ('PUBLISHED', 'ONGOING') and rd.status = 'ONGOING'
                and r.result in ('PENDING', 'HOLD')""", true, college));
        add(items, "nocWaiting", "NOC requests waiting for a decision", "/college/off-campus?tab=nocs", null, grouped(ctx, """
                select 'noc', 'NOC requests', count(*) from off_campus_noc_requests n join college_students s on s.id = n.student_id
                where s.college_id = ? and n.status = 'PENDING'""", true, college));
        add(items, "offersWaiting", "Offers the student has not answered", "/college/offers?status=OFFERED", null, grouped(ctx, """
                select 'offers', 'Offers', count(*) from college_offers o join college_students s on s.id = o.student_id
                where o.college_id = ? and o.status = 'OFFERED' and s.deleted_at is null""", true, college));
        add(items, "documentsToVerify", "Student documents to verify", "/college/students", "/college/students?open=%s", grouped(ctx, """
                select s.id, concat_ws(' ', s.first_name, s.last_name), count(*) from college_student_documents d
                join college_students s on s.id = d.student_id
                where d.college_id = ? and d.verification_status = 'PENDING' and s.deleted_at is null""", true, college));
        add(items, "deadlinesSoon", "Drives whose registration closes in 3 days", "/college/drives", "/college/drives/%s?show=Eligibility", grouped(ctx, """
                select id, title, 1 from college_drives where college_id = ? and deleted_at is null and status = 'PUBLISHED'
                and registration_deadline between ? and ?""", false, college, utc(now), utc(now.plus(3, ChronoUnit.DAYS))));
        add(items, "draftDrives", "Draft drives not yet published", "/college/drives", "/college/drives/%s", grouped(ctx,
                "select id, title, 1 from college_drives where college_id = ? and deleted_at is null and status = 'DRAFT'", false, college));
        add(items, "followUps", "Company follow-ups due", "/college/companies", "/college/companies?open=%s", grouped(ctx,
                "select id, name, 1 from college_companies where college_id = ? and deleted_at is null and next_follow_up <= ?",
                false, college, java.sql.Date.valueOf(today)));

        List<Step> setup = List.of(
                step("branches", "Add branches", "select count(*) from college_branches where college_id = ?", college, 1, "/college/settings", true),
                step("students", "Import students", "select count(*) from college_students where college_id = ? and deleted_at is null", college, 1, "/college/students/import", false),
                step("companies", "Add a company", "select count(*) from college_companies where college_id = ? and deleted_at is null", college, 1, "/college/companies", false),
                step("drives", "Create a drive", "select count(*) from college_drives where college_id = ? and deleted_at is null", college, 1, "/college/drives/new", false),
                step("team", "Invite your team", "select (select count(*) from college_members where college_id = ? and status = 'ACTIVE') - 1 + "
                        + "(select count(*) from college_invites where college_id = ? and revoked_at is null and accepted_at is null)", college, 1, "/college/team", true));
        return new Todo(items, setup);
    }

    private record Row(String id, String name, long count) {}

    private static void add(List<Item> items, String key, String label, String link, String placeLink, List<Row> rows) {
        long total = rows.stream().mapToLong(Row::count).sum();
        if (total == 0) return;
        List<Place> places = placeLink == null ? List.of()
                : rows.stream().limit(PLACES_SHOWN).map(r -> new Place(r.name(), r.count(), placeLink.formatted(r.id()))).toList();
        items.add(new Item(key, label, total, link, places, placeLink == null ? 0 : Math.max(0, rows.size() - PLACES_SHOWN)));
    }

    private Step step(String key, String label, String sql, String college, int needed, String link, boolean adminOnly) {
        Object[] args = Collections.nCopies((int) sql.chars().filter(c -> c == '?').count(), college).toArray();
        return new Step(key, label, plain(sql, args) >= needed, link, adminOnly);
    }

    private long plain(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    /**
     * Rows of (id, name, count), busiest first. With {@code byBranch} the coordinator's branch filter is added; the query
     * must then name the student table {@code s}.
     */
    private List<Row> grouped(CollegeContext ctx, String sql, boolean byBranch, Object... args) {
        List<Object> all = new ArrayList<>(List.of(args));
        if (byBranch) {
            if (!ctx.branchScope().isEmpty()) {
                sql += " and s.branch_id in (" + String.join(",", Collections.nCopies(ctx.branchScope().size(), "?")) + ")";
                ctx.branchScope().forEach(b -> all.add(b.toString()));
            }
            sql += " group by 1, 2";
        }
        List<Row> rows = new ArrayList<>(jdbc.query(sql, (rs, i) -> new Row(rs.getString(1), rs.getString(2), rs.getLong(3)), all.toArray()));
        rows.sort(Comparator.comparingLong(Row::count).reversed().thenComparing(Row::name));
        return rows;
    }

    private static Timestamp utc(Instant i) {
        return Timestamp.from(i);
    }
}
