package com.proveyu.college.application;

import com.proveyu.college.security.CollegeContext;
import com.proveyu.exam.application.AcademicYear;
import com.proveyu.shared.error.DomainException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * The programmes (degrees) of a college and how long each one lasts. The student record keeps the degree as free text and is never changed by this: the list only
 * says how many years that degree takes, so the year of study of every student is right for every kind of course (B.Tech 4, MBA 2, B.Arch 5...). A degree that is
 * not in the list is still worked out from its text by {@link AcademicYear}. The placement cell keeps the list (Settings); the examination portal reads it.
 */
@Service
@RequiredArgsConstructor
public class ProgrammeService {
    private final JdbcTemplate jdbc;
    private final AuditService audit;

    public record Programme(UUID id, String name, int courseYears, long students) {}

    /** A degree written on some students that is not in the list, with the length the rules would give it. */
    public record UnlistedDegree(String degree, long students, int suggestedYears) {}

    /** How many students there are for one branch, batch and degree (the degree as the commonest spelling of it; "Not set" when none is written). */
    public record BreakdownRow(UUID branchId, int batchYear, String programme, long students) {}

    public record ProgrammeRequest(String name, int courseYears) {}

    /** The name without case, spaces, dots and brackets: "B.Tech", "btech" and "B Tech" are the same programme. */
    public static String key(String name) {
        return name == null ? "" : name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    /** name key -> years, for the exam portal and anything that needs a student's course length. */
    @Transactional(readOnly = true)
    public Map<String, Integer> lengths(UUID collegeId) {
        Map<String, Integer> out = new HashMap<>();
        jdbc.query("select name_key, course_years from college_programmes where college_id = ?", rs -> { out.put(rs.getString(1), rs.getInt(2)); }, collegeId.toString());
        return out;
    }

    @Transactional(readOnly = true)
    public List<Programme> list(CollegeContext ctx) {
        Map<String, Long> used = studentsByKey(ctx.collegeId());
        return jdbc.query("select id, name, name_key, course_years from college_programmes where college_id = ? order by name",
                (rs, i) -> new Programme(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getInt(4), used.getOrDefault(rs.getString(3), 0L)), ctx.collegeId().toString());
    }

    @Transactional
    public Programme add(CollegeContext ctx, ProgrammeRequest r) {
        String name = clean(r.name());
        int years = years(r.courseYears());
        UUID id = UUID.randomUUID();
        try {
            jdbc.update("insert into college_programmes (id, college_id, name, name_key, course_years) values (?,?,?,?,?)", id.toString(), ctx.collegeId().toString(), name, key(name), years);
        } catch (DuplicateKeyException e) {
            throw new DomainException("There is already a programme called " + name, HttpStatus.CONFLICT, "DUPLICATE_PROGRAMME");
        }
        audit.log(ctx, "PROGRAMME_ADDED", "PROGRAMME", id, "Added programme " + name + " (" + years + " years)", null);
        return get(ctx, id);
    }

    /** Changes the length of a programme, or its name when no student has the old name written (the students' degree text is not rewritten). */
    @Transactional
    public Programme update(CollegeContext ctx, UUID id, ProgrammeRequest r) {
        Programme now = get(ctx, id);
        String name = clean(r.name());
        int years = years(r.courseYears());
        if (!key(name).equals(key(now.name())) && now.students() > 0) {
            throw new DomainException(now.students() + " student" + (now.students() == 1 ? " has" : "s have") + " " + now.name() + " written as their degree. Change the length instead, or change their degree first.",
                    HttpStatus.CONFLICT, "PROGRAMME_IN_USE");
        }
        try {
            jdbc.update("update college_programmes set name = ?, name_key = ?, course_years = ? where id = ? and college_id = ?", name, key(name), years, id.toString(), ctx.collegeId().toString());
        } catch (DuplicateKeyException e) {
            throw new DomainException("There is already a programme called " + name, HttpStatus.CONFLICT, "DUPLICATE_PROGRAMME");
        }
        audit.log(ctx, "PROGRAMME_UPDATED", "PROGRAMME", id, "Changed programme " + now.name() + " to " + name + " (" + years + " years)", null);
        return get(ctx, id);
    }

    @Transactional
    public void delete(CollegeContext ctx, UUID id) {
        Programme p = get(ctx, id);
        if (p.students() > 0) {
            throw new DomainException(p.students() + " student" + (p.students() == 1 ? " has" : "s have") + " " + p.name() + " written as their degree. Without the programme their course length falls back to what the degree text says.",
                    HttpStatus.CONFLICT, "PROGRAMME_IN_USE");
        }
        jdbc.update("delete from college_programmes where id = ? and college_id = ?", id.toString(), ctx.collegeId().toString());
        audit.log(ctx, "PROGRAMME_DELETED", "PROGRAMME", id, "Deleted programme " + p.name(), null);
    }

    /** The degrees written on students that no programme covers yet, most used first, each with the length the rules suggest. Blank degrees are not listed. */
    @Transactional(readOnly = true)
    public List<UnlistedDegree> unlisted(UUID collegeId) {
        Set<String> known = lengths(collegeId).keySet();
        // one entry per programme key (the commonest spelling stands for it), counted over every spelling
        Map<String, Map<String, Long>> spellings = new LinkedHashMap<>();
        jdbc.query("select trim(degree), count(*) from college_students where college_id = ? and deleted_at is null and degree is not null and trim(degree) <> '' group by trim(degree)",
                rs -> { spellings.computeIfAbsent(key(rs.getString(1)), k -> new HashMap<>()).merge(rs.getString(1), rs.getLong(2), Long::sum); }, collegeId.toString());
        List<UnlistedDegree> out = new ArrayList<>();
        for (Map.Entry<String, Map<String, Long>> e : spellings.entrySet()) {
            if (e.getKey().isEmpty() || known.contains(e.getKey())) continue;
            String name = e.getValue().entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey();
            out.add(new UnlistedDegree(name, e.getValue().values().stream().mapToLong(Long::longValue).sum(), AcademicYear.courseYears(name)));
        }
        out.sort(Comparator.comparingLong(UnlistedDegree::students).reversed().thenComparing(UnlistedDegree::degree));
        return out;
    }

    /** Adds the listed degrees (the ones that really are written on students) to the list with the length the rules suggest; the placement cell can change each one after. */
    @Transactional
    public List<Programme> adopt(CollegeContext ctx, List<String> degrees) {
        Set<String> wanted = new HashSet<>();
        for (String d : degrees == null ? List.<String>of() : degrees) wanted.add(key(d));
        List<Programme> added = new ArrayList<>();
        for (UnlistedDegree u : unlisted(ctx.collegeId())) {
            if (!wanted.contains(key(u.degree()))) continue;
            added.add(add(ctx, new ProgrammeRequest(u.degree(), u.suggestedYears())));
        }
        return added;
    }

    /** Every student of the college (or of the coordinator's branches) counted by branch, batch and degree: the screens add it up any way they need, so no number has to be asked for twice. */
    @Transactional(readOnly = true)
    public List<BreakdownRow> breakdown(CollegeContext ctx) {
        StringBuilder sql = new StringBuilder("select branch_id, batch_year, trim(degree), count(*) from college_students where college_id = ? and deleted_at is null");
        List<Object> args = new ArrayList<>(List.of(ctx.collegeId().toString()));
        if (!ctx.branchScope().isEmpty()) {
            sql.append(" and branch_id in (").append(String.join(",", Collections.nCopies(ctx.branchScope().size(), "?"))).append(")");
            ctx.branchScope().forEach(b -> args.add(b.toString()));
        }
        sql.append(" group by branch_id, batch_year, trim(degree)");
        record Raw(UUID branch, int batch, String degree, long n) {}
        List<Raw> raw = jdbc.query(sql.toString(), (rs, i) -> new Raw(rs.getString(1) == null ? null : UUID.fromString(rs.getString(1)), rs.getInt(2), rs.getString(3), rs.getLong(4)), args.toArray());
        // one name per programme key: the spelling most students use
        Map<String, Map<String, Long>> spellings = new HashMap<>();
        for (Raw r : raw) if (r.degree() != null && !key(r.degree()).isEmpty()) spellings.computeIfAbsent(key(r.degree()), k -> new HashMap<>()).merge(r.degree(), r.n(), Long::sum);
        Map<String, String> names = new HashMap<>();
        spellings.forEach((k, m) -> names.put(k, m.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey()));
        Map<String, BreakdownRow> out = new LinkedHashMap<>();
        for (Raw r : raw) {
            String name = r.degree() == null || key(r.degree()).isEmpty() ? "Not set" : names.get(key(r.degree()));
            out.merge(r.branch() + "|" + r.batch() + "|" + name, new BreakdownRow(r.branch(), r.batch(), name, r.n()),
                    (a, b) -> new BreakdownRow(a.branchId(), a.batchYear(), a.programme(), a.students() + b.students()));
        }
        return new ArrayList<>(out.values());
    }

    private Programme get(CollegeContext ctx, UUID id) {
        return list(ctx).stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow(() -> new DomainException("Programme not found", HttpStatus.NOT_FOUND, "NOT_FOUND"));
    }

    private Map<String, Long> studentsByKey(UUID collegeId) {
        Map<String, Long> out = new HashMap<>();
        jdbc.query("select trim(degree), count(*) from college_students where college_id = ? and deleted_at is null and degree is not null group by trim(degree)",
                rs -> { out.merge(key(rs.getString(1)), rs.getLong(2), Long::sum); }, collegeId.toString());
        return out;
    }

    private static String clean(String name) {
        String n = name == null ? "" : name.trim().replaceAll("\\s+", " ");
        if (n.isEmpty() || key(n).isEmpty()) throw new DomainException("Write the name of the programme, for example B.Tech", HttpStatus.BAD_REQUEST, "NAME_REQUIRED");
        if (n.length() > 100) throw new DomainException("The name is too long (100 characters at most)", HttpStatus.BAD_REQUEST, "NAME_TOO_LONG");
        return n;
    }

    private static int years(int y) {
        if (y < 1 || y > 8) throw new DomainException("A course lasts 1 to 8 years", HttpStatus.BAD_REQUEST, "INVALID_YEARS");
        return y;
    }
}
