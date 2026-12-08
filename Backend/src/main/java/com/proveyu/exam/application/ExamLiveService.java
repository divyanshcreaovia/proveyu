package com.proveyu.exam.application;

import com.proveyu.exam.domain.ExamRole;
import com.proveyu.exam.security.ExamContext;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The control-room board of the examination portal: every paper that is on now and every student of it, built for a thousand students and more. Unlike
 * the per-paper monitor it reads everything with a few SQL queries (no per-student object building), sends each student as a small cell, and keeps the
 * result for {@link #CACHE} so twenty people watching the board cost one computation. Head, coordinator and dean see every department; an HOD sees the
 * papers and students of their own departments only (filtered by department id in SQL). Teachers are refused by the caller.
 */
@Service
@RequiredArgsConstructor
public class ExamLiveService {

    static final Duration LEAD = Duration.ofMinutes(30);
    static final Duration TAIL = Duration.ofMinutes(60);
    static final Duration TAIL_WRITING = Duration.ofHours(6);
    /** Writing, but nothing saved for this long: shown as idle (stuck, away or offline). */
    static final Duration IDLE = Duration.ofMinutes(5);
    static final Duration CACHE = Duration.ofSeconds(4);
    /** Minutes of history in the events-per-minute chart. */
    static final int MINUTES = 60;
    static final int FEED = 40;
    static final int ATTENTION = 25;
    private static final String SWITCH_KINDS = "'TAB_HIDDEN','WINDOW_BLUR','SHARE_STOPPED','FULLSCREEN_EXIT'";
    /** Upper bounds (minutes) of the time-left buckets; the last bucket is everything above. */
    static final int[] TIME_LEFT_BUCKETS = {5, 10, 20, 30, 60};

    private final JdbcTemplate jdbc;
    private final com.proveyu.college.application.ProgrammeService programmeService;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    /** One paper on the board with its counts. phase: UPCOMING, LIVE or ENDED. */
    public record Paper(UUID id, String code, String name, String cycle, Instant startsAt, Instant endsAt, String phase, int total, int notStarted, int writing,
                        int idle, int submitted, int flagged) {}

    public record Dept(UUID id, String code, String name, int total, int notStarted, int writing, int idle, int submitted, int flagged) {}

    /**
     * One student of one paper, kept small (a board can hold thousands): a = attempt id (null = not started), n = name, r = roll number, d = index in depts,
     * p = index in papers, s = status (N not started, W writing, I idle, T time up, S submitted), t = times the student left the test, c = camera / voice
     * events, k = risk score, x = auto-submitted, dl / la = deadline and last activity in epoch seconds, b = batch year, y = year of study (1 = first year ... 0 = passed out),
     * f = in the final year of the course, g = index in programmes (the degree as written).
     */
    public record Cell(UUID a, String n, String r, int d, int p, char s, int t, int c, int k, boolean x, Long dl, Long la, int b, int y, boolean f, int g) {}

    public record Event(Instant at, UUID paperId, UUID attemptId, UUID eventId, String student, String roll, String paper, String kind, boolean ai, boolean shot) {}

    /** The whole board. cells is null when the caller asked for the summary only. */
    public record Board(Instant serverNow, boolean allDepartments, int total, int notStarted, int writing, int idle, int submitted, int flagged, int watch, int high,
                        List<Paper> papers, List<Dept> depts, List<String> programmes, List<Cell> cells, List<Cell> attention, int[] leftPerMinute, int[] cameraPerMinute,
                        int[] timeLeft, List<Event> feed, String scope, List<Slot> slots) {}

    /** A paper that is not on the board but near it: about to start (UPCOMING), or over (ENDED). The strip above the board lists these. */
    public record Slot(UUID id, String code, String name, String cycle, Instant startsAt, Instant endsAt, String phase) {}

    private record Cached(Instant at, Board board) {}

    private record PaperRow(UUID id, String code, String name, String cycle, Instant startsAt, Instant endsAt, UUID testId) {}

    @Transactional(readOnly = true)
    public Board board(ExamContext ctx, boolean withCells) { return board(ctx, withCells, null); }

    /**
     * scope: null or "live" = only the papers being written now (the default); "all" = every paper from 30 minutes before the start to an hour after the end;
     * a paper id = that one paper, whatever its phase (the record of an exam that is over).
     */
    @Transactional(readOnly = true)
    public Board board(ExamContext ctx, boolean withCells, String scope) {
        String sc = scope == null || scope.isBlank() ? "live" : scope.trim();
        if (!sc.equals("live") && !sc.equals("all")) { try { sc = UUID.fromString(sc).toString(); } catch (IllegalArgumentException e) { throw new com.proveyu.shared.error.DomainException("Unknown board scope", org.springframework.http.HttpStatus.BAD_REQUEST, "BAD_SCOPE"); } }
        String key = ctx.collegeId() + "|" + ctx.role() + "|" + new TreeSet<>(ctx.departmentIds()) + "|" + sc;
        Instant now = Instant.now();
        Cached c = cache.get(key);
        if (c == null || c.at().plus(CACHE).isBefore(now)) {
            c = new Cached(now, compute(ctx, now, sc));
            cache.put(key, c);
            if (cache.size() > 500) cache.entrySet().removeIf(e -> e.getValue().at().plus(CACHE).isBefore(now)); // old keys of other colleges
        }
        Board b = c.board();
        return withCells ? b : new Board(b.serverNow(), b.allDepartments(), b.total(), b.notStarted(), b.writing(), b.idle(), b.submitted(), b.flagged(), b.watch(),
                b.high(), b.papers(), b.depts(), b.programmes(), null, b.attention(), b.leftPerMinute(), b.cameraPerMinute(), b.timeLeft(), b.feed(), b.scope(), b.slots());
    }

    private Board compute(ExamContext ctx, Instant now, String scope) {
        boolean all = ctx.role().seesAllDepartments() || ctx.departmentIds().isEmpty(); // same rule as ExamContext.sees
        String own = ids(ctx.departmentIds());
        // ---- papers on now (an HOD: only papers given to one of their departments)
        boolean one = !scope.equals("live") && !scope.equals("all");
        // live: started, and not over (or somebody still writing); all: the old window around the exam; one paper: that paper whenever it was
        String window = one ? " and p.id = ?"
                : scope.equals("all") ? " and p.starts_at <= ? and (p.ends_at >= ? or (p.ends_at >= ? and exists (select 1 from prep_attempts a where a.test_id = p.test_id and a.submitted_at is null)))"
                : " and p.starts_at <= ? and (p.ends_at >= ? or (p.ends_at >= ? and exists (select 1 from prep_attempts a where a.test_id = p.test_id and a.submitted_at is null)))";
        Object[] args = one ? new Object[]{ctx.collegeId().toString(), scope}
                : new Object[]{ctx.collegeId().toString(), Timestamp.from(scope.equals("all") ? now.plus(LEAD) : now), Timestamp.from(scope.equals("all") ? now.minus(TAIL) : now),
                        Timestamp.from(now.minus(TAIL_WRITING))};
        String audience = all ? "" : " and exists (select 1 from campus_exam_paper_audience au where au.paper_id = p.id and au.branch_id in (" + own + "))";
        List<PaperRow> papers = jdbc.query("""
                select p.id, s.code, s.name, c.name, p.starts_at, p.ends_at, p.test_id
                  from campus_exam_papers p join campus_exam_cycles c on c.id = p.cycle_id join campus_exam_subjects s on s.id = p.subject_id
                 where p.college_id = ? and c.status = 'PUBLISHED' and p.test_id is not null""" + window + audience + """
                 order by p.starts_at, s.code""",
                (rs, i) -> new PaperRow(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getString(3), rs.getString(4), rs.getTimestamp(5).toInstant(),
                        rs.getTimestamp(6).toInstant(), UUID.fromString(rs.getString(7))), args);
        Map<UUID, Integer> paperIdx = new HashMap<>();
        for (int i = 0; i < papers.size(); i++) paperIdx.put(papers.get(i).id(), i);
        // ---- departments of the college (names for the board)
        List<Object[]> branches = jdbc.query("select id, code, name from college_branches where college_id = ? order by code",
                (rs, i) -> new Object[]{UUID.fromString(rs.getString(1)), rs.getString(2), rs.getString(3)}, ctx.collegeId().toString());
        Map<UUID, Integer> deptIdx = new HashMap<>();
        List<Object[]> deptList = new ArrayList<>();
        // ---- one row per student per paper (the audience snapshot taken at publish), with the attempt if there is one
        List<Cell> cells = new ArrayList<>();
        Map<UUID, Cell> byAttempt = new HashMap<>();
        // the degree of each student as written (one entry per distinct text, whatever its case), and the year of study counted from the college's own academic year
        Map<String, Integer> programmes = new HashMap<>();
        List<String> programmeNames = new ArrayList<>();
        java.time.LocalDate today = java.time.LocalDate.now();
        int month = startMonth(ctx.collegeId());
        Map<String, Integer> listed = programmeService.lengths(ctx.collegeId());
        if (!papers.isEmpty()) {
            jdbc.query("""
                    select ps.paper_id, st.roll_number, st.first_name, st.last_name, st.branch_id, a.id, a.deadline_at, a.submitted_at, a.updated_at,
                           a.auto_submit_reason, a.ai_warning_count,
                           (select count(*) from prep_proctor_events e where a.id is not null and e.attempt_id = a.id and e.kind in (""" + SWITCH_KINDS + """
                    )), st.batch_year, st.degree, pr.course_years
                      from campus_exam_paper_students ps join campus_exam_papers p on p.id = ps.paper_id
                      join college_students st on st.id = ps.student_id and st.deleted_at is null
                      left join campus_exam_student_profile pr on pr.student_id = st.id
                      left join prep_attempts a on a.test_id = p.test_id and a.user_id = st.user_id
                     where ps.paper_id in (""" + ids(paperIdx.keySet()) + ")" + (all ? "" : " and st.branch_id in (" + own + ")") + " order by st.roll_number",
                    rs -> {
                        UUID branch = rs.getString(5) == null ? null : UUID.fromString(rs.getString(5));
                        int d = deptIdx.computeIfAbsent(branch == null ? new UUID(0, 0) : branch, b -> {
                            Object[] info = branches.stream().filter(x -> x[0].equals(b)).findFirst().orElse(new Object[]{b, "-", "No department"});
                            deptList.add(info);
                            return deptList.size() - 1;
                        });
                        String attempt = rs.getString(6);
                        Timestamp deadline = rs.getTimestamp(7), submitted = rs.getTimestamp(8), updated = rs.getTimestamp(9);
                        String auto = rs.getString(10);
                        int camera = rs.getInt(11), left = rs.getInt(12);
                        int batch = rs.getInt(13);
                        String degree = rs.getString(14) == null || rs.getString(14).isBlank() ? "Not set" : rs.getString(14).trim();
                        Integer set = (Integer) rs.getObject(15);
                        int years = AcademicYear.courseYears(rs.getString(14), set, listed);
                        int year = AcademicYear.yearOfStudy(batch, years, today, month);
                        int g = programmes.computeIfAbsent(degree.toLowerCase(Locale.ROOT), k -> { programmeNames.add(degree); return programmeNames.size() - 1; });
                        char s;
                        if (attempt == null) s = 'N';
                        else if (submitted != null) s = 'S';
                        else if (deadline != null && now.isAfter(deadline.toInstant())) s = 'T';
                        else if (updated != null && updated.toInstant().plus(IDLE).isBefore(now)) s = 'I';
                        else s = 'W';
                        int risk = left * 2 + camera + (auto != null ? 6 : 0);
                        String name = ((rs.getString(3) == null ? "" : rs.getString(3)) + " " + (rs.getString(4) == null ? "" : rs.getString(4))).trim();
                        Cell cell = new Cell(attempt == null ? null : UUID.fromString(attempt), name, rs.getString(2), d, paperIdx.get(UUID.fromString(rs.getString(1))), s,
                                left, camera, risk, auto != null, deadline == null ? null : deadline.toInstant().getEpochSecond(),
                                updated == null ? null : updated.toInstant().getEpochSecond(), batch, year, AcademicYear.isFinalYear(year, years), g);
                        cells.add(cell);
                        if (cell.a() != null) byAttempt.put(cell.a(), cell);
                    });
        }
        // ---- counts per paper, per department and in total
        int[][] perPaper = new int[papers.size()][6], perDept = new int[deptList.size()][6]; // total, notStarted, writing(+timeUp), idle, submitted, flagged
        int[] tot = new int[6];
        int watch = 0, high = 0;
        int[] timeLeft = new int[TIME_LEFT_BUCKETS.length + 1];
        for (Cell x : cells) {
            int col = switch (x.s()) { case 'N' -> 1; case 'S' -> 4; case 'I' -> 3; default -> 2; };
            for (int[] row : List.of(perPaper[x.p()], perDept[x.d()], tot)) {
                row[0]++;
                row[col]++;
                if (x.k() > 0) row[5]++;
            }
            if (x.k() >= 4) high++; else if (x.k() > 0) watch++;
            if ((x.s() == 'W' || x.s() == 'I') && x.dl() != null) {
                long min = Math.max(0, (x.dl() - now.getEpochSecond()) / 60);
                int b = 0;
                while (b < TIME_LEFT_BUCKETS.length && min >= TIME_LEFT_BUCKETS[b]) b++;
                timeLeft[b]++;
            }
        }
        List<Paper> paperViews = new ArrayList<>();
        for (int i = 0; i < papers.size(); i++) {
            PaperRow p = papers.get(i);
            int[] n = perPaper[i];
            String phase = now.isBefore(p.startsAt()) ? "UPCOMING" : (now.isAfter(p.endsAt()) && n[2] + n[3] == 0) ? "ENDED" : "LIVE";
            paperViews.add(new Paper(p.id(), p.code(), p.name(), p.cycle(), p.startsAt(), p.endsAt(), phase, n[0], n[1], n[2], n[3], n[4], n[5]));
        }
        List<Dept> deptViews = new ArrayList<>();
        for (int i = 0; i < deptList.size(); i++) {
            Object[] info = deptList.get(i);
            int[] n = perDept[i];
            deptViews.add(new Dept((UUID) info[0], (String) info[1], (String) info[2], n[0], n[1], n[2], n[3], n[4], n[5]));
        }
        // ---- proctoring events of the last hour: per minute, and the newest for the feed
        int[] leftPerMin = new int[MINUTES], camPerMin = new int[MINUTES];
        List<Event> feed = new ArrayList<>();
        if (!byAttempt.isEmpty()) {
            long nowMin = now.getEpochSecond() / 60;
            Set<UUID> tests = new HashSet<>();
            papers.forEach(p -> tests.add(p.testId()));
            jdbc.query("""
                    select e.id, e.attempt_id, e.kind, e.occurred_at, e.screenshot_path is not null
                      from prep_proctor_events e join prep_attempts a on a.id = e.attempt_id
                     where a.test_id in (""" + ids(tests) + ") and e.occurred_at >= ? order by e.occurred_at desc",
                    rs -> {
                        UUID attempt = UUID.fromString(rs.getString(2));
                        Cell x = byAttempt.get(attempt);
                        if (x == null) return; // a student of another department (HOD view)
                        String kind = rs.getString(3);
                        boolean ai = !SWITCH_KINDS.contains("'" + kind + "'");
                        Instant at = rs.getTimestamp(4).toInstant();
                        int idx = MINUTES - 1 - (int) (nowMin - at.getEpochSecond() / 60);
                        if (idx >= 0 && idx < MINUTES) (ai ? camPerMin : leftPerMin)[idx]++;
                        if (feed.size() < FEED) {
                            PaperRow p = papers.get(x.p());
                            feed.add(new Event(at, p.id(), attempt, UUID.fromString(rs.getString(1)), x.n(), x.r(), p.code(), kind, ai, rs.getBoolean(5)));
                        }
                    }, Timestamp.from(now.minus(Duration.ofMinutes(MINUTES))));
        }
        // ---- who needs a look first: riskiest, then idle, then time up
        List<Cell> attention = cells.stream().filter(x -> x.k() > 0 || x.s() == 'I' || x.s() == 'T')
                .sorted(Comparator.comparingInt((Cell x) -> -x.k()).thenComparing(x -> x.s() == 'I' ? 0 : x.s() == 'T' ? 1 : 2).thenComparing(Cell::r, Comparator.nullsLast(String::compareTo)))
                .limit(ATTENTION).toList();
        // ---- papers near the board but not on it (live view only): about to start in the next 30 minutes, or over within the last hour
        List<Slot> slots = new ArrayList<>();
        if (scope.equals("live")) {
            jdbc.query("""
                    select p.id, s.code, s.name, c.name, p.starts_at, p.ends_at
                      from campus_exam_papers p join campus_exam_cycles c on c.id = p.cycle_id join campus_exam_subjects s on s.id = p.subject_id
                     where p.college_id = ? and c.status = 'PUBLISHED' and p.test_id is not null and p.starts_at <= ? and p.ends_at >= ?""" + audience + " order by p.starts_at, s.code",
                    rs -> {
                        UUID id = UUID.fromString(rs.getString(1));
                        if (paperIdx.containsKey(id)) return;
                        Instant st = rs.getTimestamp(5).toInstant(), en = rs.getTimestamp(6).toInstant();
                        slots.add(new Slot(id, rs.getString(2), rs.getString(3), rs.getString(4), st, en, now.isBefore(st) ? "UPCOMING" : "ENDED"));
                    }, ctx.collegeId().toString(), Timestamp.from(now.plus(LEAD)), Timestamp.from(now.minus(TAIL)));
        }
        return new Board(now, all, tot[0], tot[1], tot[2], tot[3], tot[4], tot[5], watch, high, paperViews, deptViews, programmeNames, cells, attention,
                leftPerMin, camPerMin, timeLeft, feed, scope, slots);
    }

    /** The papers that have started, newest first: what the head picks from to open the record of an exam that is over. An HOD sees the papers of the own department. */
    @Transactional(readOnly = true)
    public List<Slot> past(ExamContext ctx) {
        boolean all = ctx.role().seesAllDepartments() || ctx.departmentIds().isEmpty();
        String audience = all ? "" : " and exists (select 1 from campus_exam_paper_audience au where au.paper_id = p.id and au.branch_id in (" + ids(ctx.departmentIds()) + "))";
        return jdbc.query("""
                select p.id, s.code, s.name, c.name, p.starts_at, p.ends_at
                  from campus_exam_papers p join campus_exam_cycles c on c.id = p.cycle_id join campus_exam_subjects s on s.id = p.subject_id
                 where p.college_id = ? and c.status = 'PUBLISHED' and p.test_id is not null and p.starts_at <= ?""" + audience + " order by p.starts_at desc limit 200",
                (rs, i) -> { Instant st = rs.getTimestamp(5).toInstant(), en = rs.getTimestamp(6).toInstant(); Instant n = Instant.now();
                    return new Slot(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getString(3), rs.getString(4), st, en, n.isBefore(st) ? "UPCOMING" : n.isAfter(en) ? "ENDED" : "LIVE"); },
                ctx.collegeId().toString(), Timestamp.from(Instant.now()));
    }

    private int startMonth(UUID collegeId) {
        List<Integer> m = jdbc.query("select academic_year_start_month from campus_exam_settings where college_id = ?", (rs, i) -> rs.getInt(1), collegeId.toString());
        return m.isEmpty() ? AcademicYear.DEFAULT_START_MONTH : AcademicYear.validMonth(m.get(0));
    }

    /** UUIDs as a quoted SQL list (UUIDs only, nothing to escape); an empty set gives a list that matches nothing. */
    private static String ids(Collection<UUID> ids) {
        return ids.isEmpty() ? "'-'" : String.join(",", ids.stream().map(id -> "'" + id + "'").toList());
    }

    /** For the controller: the live board is for the head, coordinator, dean and HOD. */
    public static boolean allowed(ExamContext ctx) {
        return ctx.role() != ExamRole.TEACHER;
    }
}
