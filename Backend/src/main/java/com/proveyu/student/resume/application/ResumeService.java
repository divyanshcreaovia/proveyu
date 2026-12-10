package com.proveyu.student.resume.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.proveyu.college.application.dto.StudentDtos.DocumentResponse;
import com.proveyu.college.domain.CollegeEnums.DocType;
import com.proveyu.shared.error.DomainException;
import com.proveyu.student.application.StudentPortalService;
import com.proveyu.student.application.StudentPortalService.PortalProfile;
import com.proveyu.student.interview.application.AiGateway;
import com.proveyu.student.resume.domain.StudentResume;
import com.proveyu.student.resume.domain.StudentResumeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** The student's resumes: storage, the PDF, the ATS check, the AI helpers and the import from an old PDF. */
@Service
@RequiredArgsConstructor
public class ResumeService {

    static final int MAX_RESUMES = 10;
    static final int MAX_JSON = 300_000;
    static final int MAX_HTML = 2_000_000;
    private static final int AI_PER_MINUTE = 12;

    public record Summary(UUID id, String title, String templateKey, Integer atsScore, Instant atsCheckedAt, Instant updatedAt) {}

    public record Detail(UUID id, String title, String templateKey, JsonNode theme, JsonNode data, Integer atsScore, JsonNode atsReport,
                         Instant atsCheckedAt, Instant createdAt, Instant updatedAt) {}

    private final StudentResumeRepository repository;
    private final ObjectMapper json;
    private final ResumeRenderClient renderer;
    private final StudentPortalService portal;
    private final AiGateway ai;

    private final Map<UUID, Deque<Long>> aiCalls = new ConcurrentHashMap<>();

    // ------------------------------------------------------------------ CRUD

    @Transactional(readOnly = true)
    public List<Summary> list(UUID userId) {
        return repository.findAllByUserIdOrderByUpdatedAtDesc(userId).stream()
                .map(r -> new Summary(r.getId(), r.getTitle(), r.getTemplateKey(), r.getAtsScore(), r.getAtsCheckedAt(), r.getUpdatedAt())).toList();
    }

    @Transactional(readOnly = true)
    public Detail get(UUID userId, UUID id) {
        return detail(own(userId, id));
    }

    @Transactional
    public Detail create(UUID userId, String title, String templateKey, boolean prefill, JsonNode data) {
        if (repository.countByUserId(userId) >= MAX_RESUMES) {
            throw new DomainException("You can keep up to " + MAX_RESUMES + " resumes. Delete one to make room.", HttpStatus.CONFLICT, "RESUME_LIMIT");
        }
        String tpl = template(templateKey);
        JsonNode content = data != null && data.isObject() ? data : prefill ? prefill(userId) : blank();
        StudentResume r = repository.save(StudentResume.builder().id(UUID.randomUUID()).userId(userId).title(cleanTitle(title)).templateKey(tpl)
                .theme(write(defaultTheme(tpl))).data(write(content)).build());
        return detail(r);
    }

    @Transactional
    public Detail save(UUID userId, UUID id, String title, String templateKey, JsonNode theme, JsonNode data) {
        StudentResume r = own(userId, id);
        if (title != null) r.setTitle(cleanTitle(title));
        if (templateKey != null) r.setTemplateKey(template(templateKey));
        if (theme != null) r.setTheme(write(requireObject(theme, "theme")));
        if (data != null) r.setData(write(requireObject(data, "data")));
        return detail(repository.save(r));
    }

    @Transactional
    public Detail duplicate(UUID userId, UUID id) {
        StudentResume src = own(userId, id);
        if (repository.countByUserId(userId) >= MAX_RESUMES) {
            throw new DomainException("You can keep up to " + MAX_RESUMES + " resumes. Delete one to make room.", HttpStatus.CONFLICT, "RESUME_LIMIT");
        }
        String title = src.getTitle().length() > 100 ? src.getTitle().substring(0, 100) : src.getTitle();
        StudentResume copy = repository.save(StudentResume.builder().id(UUID.randomUUID()).userId(userId).title(title + " (copy)").templateKey(src.getTemplateKey())
                .theme(src.getTheme()).data(src.getData()).build());
        return detail(copy);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        repository.delete(own(userId, id));
    }

    // ------------------------------------------------------------------ PDF

    public byte[] pdf(UUID userId, UUID id, String html) {
        own(userId, id);
        return renderer.pdf(checkHtml(html));
    }

    /** Renders the PDF and stores it in the document locker as the student's RESUME, so the placement cell sees the same file. (The render runs outside any transaction; the upload has its own.) */
    public DocumentResponse saveToLocker(UUID userId, UUID id, String html) {
        StudentResume r = own(userId, id);
        byte[] pdf = renderer.pdf(checkHtml(html));
        String name = fileName(r.getTitle());
        return portal.upload(userId, DocType.RESUME, r.getTitle(), new BytesFile(name, "application/pdf", pdf));
    }

    public static String fileName(String title) {
        String base = title.replaceAll("[^A-Za-z0-9._ -]", "").trim().replaceAll("\\s+", "_");
        return (base.isEmpty() ? "resume" : base) + ".pdf";
    }

    // ------------------------------------------------------------------ ATS

    /**
     * Scores a saved resume. With the rendered pages the real PDF is checked; without them (or when the renderer is down) the resume data is used.
     * Not one transaction on purpose: the render can take seconds, and a database connection must not wait for it.
     */
    public AtsScorer.Report ats(UUID userId, UUID id, String jobDescription, String html) {
        StudentResume r = own(userId, id);
        AtsScorer.Report report = null;
        if (html != null && !html.isBlank()) {
            try {
                byte[] pdf = renderer.pdf(checkHtml(html));
                PdfText.Extracted x = PdfText.read(pdf);
                report = AtsScorer.score(x.text(), x.pages(), true, jobDescription);
            } catch (DomainException e) {
                if (e.getStatus() != HttpStatus.SERVICE_UNAVAILABLE) throw e;
            }
        }
        if (report == null) report = AtsScorer.score(ResumeText.from(parse(r.getData())), 0, false, jobDescription);
        r.setAtsScore(report.score());
        r.setAtsReport(write(json.valueToTree(report)));
        r.setAtsCheckedAt(Instant.now());
        repository.save(r);
        return report;
    }

    /** Scores any PDF the student uploads (not saved anywhere). */
    public AtsScorer.Report atsUpload(MultipartFile file, String jobDescription) {
        PdfText.Extracted x = PdfText.read(bytes(file));
        return AtsScorer.score(x.text(), x.pages(), true, jobDescription);
    }

    public JsonNode importPdf(MultipartFile file) {
        PdfText.Extracted x = PdfText.read(bytes(file));
        if (x.text().trim().length() < 40) {
            throw new DomainException("No text could be read from this PDF. It may be a scanned image.", HttpStatus.BAD_REQUEST, "RESUME_PDF_EMPTY");
        }
        byte[] pdf = bytes(file);
        // Two readings: as laid out on the page, and in the order written in the file (better for two-column pages). The one that makes more sense wins.
        JsonNode visual = ResumeImporter.parse(PdfText.readVisual(pdf), json);
        JsonNode written = ResumeImporter.parse(x.text(), json);
        return ResumeImporter.quality(written) > ResumeImporter.quality(visual) ? written : visual;
    }

    // ------------------------------------------------------------------ prefill

    /** A first draft from what the college already knows about the student. */
    @Transactional(readOnly = true)
    public JsonNode prefill(UUID userId) {
        PortalProfile p = portal.profile(userId);
        ObjectNode root = blank();
        ObjectNode b = (ObjectNode) root.get("basics");
        b.put("name", nz(p.name()));
        b.put("email", nz(p.email()));
        b.put("phone", nz(p.phone()));
        b.put("linkedin", nz(p.linkedinUrl()));
        b.put("github", nz(p.githubUrl()));
        for (JsonNode s : root.get("sections")) {
            ArrayNode items = (ArrayNode) s.get("items");
            switch (s.path("type").asText()) {
                case "education" -> {
                    ObjectNode it = item(items);
                    it.put("title", nz(p.collegeName()));
                    String degree = (nz(p.degree()) + (p.branch() == null || p.branch().isBlank() ? "" : (p.degree() == null || p.degree().isBlank() ? "" : " in ") + p.branch())).trim();
                    it.put("subtitle", degree);
                    if (p.batchYear() != null) it.put("end", String.valueOf(p.batchYear()));
                    if (p.cgpa() != null) it.put("meta", "CGPA: " + p.cgpa().stripTrailingZeros().toPlainString());
                    if (p.twelfthPercent() != null) { ObjectNode x = item(items); x.put("title", "Class XII"); x.put("meta", p.twelfthPercent().stripTrailingZeros().toPlainString() + "%"); }
                    if (p.tenthPercent() != null) { ObjectNode x = item(items); x.put("title", "Class X"); x.put("meta", p.tenthPercent().stripTrailingZeros().toPlainString() + "%"); }
                }
                case "skills" -> {
                    if (p.skills() != null && !p.skills().isEmpty()) {
                        ObjectNode it = item(items);
                        it.put("title", "Technical skills");
                        it.put("text", String.join(", ", p.skills()));
                    }
                }
                default -> { }
            }
        }
        return root;
    }

    /** An empty resume: the usual sections for a fresher, in the order recruiters read them. */
    static ObjectNode blank() {
        ObjectMapper om = new ObjectMapper();
        ObjectNode root = om.createObjectNode();
        root.put("version", 1);
        ObjectNode b = root.putObject("basics");
        for (String k : new String[]{"name", "headline", "email", "phone", "location", "website", "linkedin", "github"}) b.put(k, "");
        ArrayNode sections = root.putArray("sections");
        String[][] defs = {{"summary", "Summary"}, {"education", "Education"}, {"skills", "Skills"}, {"projects", "Projects"}, {"experience", "Experience"},
                {"certifications", "Certifications"}, {"achievements", "Achievements"}};
        for (String[] d : defs) {
            ObjectNode s = sections.addObject();
            s.put("id", "s-" + d[0]);
            s.put("type", d[0]);
            s.put("title", d[1]);
            s.put("visible", !d[0].equals("experience") && !d[0].equals("certifications") && !d[0].equals("achievements"));
            s.putArray("items");
        }
        return root;
    }

    private static ObjectNode item(ArrayNode items) {
        ObjectNode it = items.addObject();
        it.put("id", "i-" + UUID.randomUUID().toString().substring(0, 8));
        for (String k : new String[]{"title", "subtitle", "location", "start", "end", "meta", "url", "text"}) it.put(k, "");
        it.put("current", false);
        it.putArray("bullets");
        return it;
    }

    static ObjectNode defaultTheme(String template) {
        ObjectNode t = new ObjectMapper().createObjectNode();
        t.put("accent", switch (template) { case "modern" -> "#0f766e"; case "professional" -> "#1e3a8a"; case "compact" -> "#334155"; case "minimal" -> "#111827"; default -> "#1f2937"; });
        t.put("font", template.equals("classic") ? "serif" : "inter");
        t.put("fontSize", 10);
        t.put("lineHeight", 1.35);
        t.put("margin", 14);
        t.put("dateFormat", "MMM YYYY");
        return t;
    }

    // ------------------------------------------------------------------ AI

    public List<String> improveBullet(UUID userId, String role, String text, String jobDescription) {
        throttle(userId);
        if (text == null || text.isBlank()) throw new DomainException("Write a bullet first, then improve it.", HttpStatus.BAD_REQUEST, "RESUME_AI_EMPTY");
        String system = "You rewrite resume bullet points for a fresh graduate in India applying for software and technical jobs. "
                + "Rules: start with a strong past-tense action verb; one sentence, 12 to 25 words; keep every fact from the original and do NOT invent numbers, "
                + "tools or results; if the original has a number keep it; if it has none, do not add one. No first person. No buzzwords. "
                + "Give exactly 3 different rewrites.";
        String user = "Role or project: " + clip(role, 120) + "\nOriginal bullet: " + clip(text, 400)
                + (jobDescription == null || jobDescription.isBlank() ? "" : "\nJob description (use its wording only where it is true): " + clip(jobDescription, 1500));
        JsonNode r = ai.chatJson(system, user, 0.5,
                "{\"type\":\"object\",\"required\":[\"suggestions\"],\"properties\":{\"suggestions\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}}}}");
        List<String> out = new ArrayList<>();
        for (JsonNode s : r.path("suggestions")) {
            String v = s.asText("").replace("**", "").trim();
            if (v.startsWith("•") || v.startsWith("-")) v = v.substring(1).trim();
            if (v.length() >= 10 && out.size() < 3) out.add(clip(v, 300));
        }
        if (out.isEmpty()) throw new DomainException("The AI could not rewrite this bullet. Try again.", HttpStatus.BAD_GATEWAY, "RESUME_AI_EMPTY");
        return out;
    }

    public String writeSummary(UUID userId, UUID id) {
        throttle(userId);
        StudentResume r = own(userId, id);
        String content = ResumeText.from(parse(r.getData()));
        if (content.length() < 80) throw new DomainException("Add your education, skills or a project first, so the summary has something to say.", HttpStatus.BAD_REQUEST, "RESUME_AI_EMPTY");
        String system = "You write the 2 to 3 sentence professional summary at the top of a fresh graduate's resume. Use only facts in the resume text. "
                + "No first person (no \"I\"), no buzzwords like \"passionate\" or \"hard-working\", no invented numbers. 35 to 60 words.";
        JsonNode j = ai.chatJson(system, clip(content, 4000), 0.5,
                "{\"type\":\"object\",\"required\":[\"summary\"],\"properties\":{\"summary\":{\"type\":\"string\"}}}");
        String s = j.path("summary").asText("").replace("**", "").trim();
        if (s.length() < 30) throw new DomainException("The AI could not write the summary. Try again.", HttpStatus.BAD_GATEWAY, "RESUME_AI_EMPTY");
        return clip(s, 600);
    }

    private void throttle(UUID userId) {
        Deque<Long> q = aiCalls.computeIfAbsent(userId, k -> new ArrayDeque<>());
        long now = System.currentTimeMillis();
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() > 60_000) q.pollFirst();
            if (q.size() >= AI_PER_MINUTE) throw new DomainException("Too many AI requests. Wait a minute and try again.", HttpStatus.TOO_MANY_REQUESTS, "RESUME_AI_RATE");
            q.addLast(now);
        }
    }

    // ------------------------------------------------------------------ helpers

    private StudentResume own(UUID userId, UUID id) {
        return repository.findByIdAndUserId(id, userId).orElseThrow(() -> new DomainException("Resume not found", HttpStatus.NOT_FOUND, "RESUME_NOT_FOUND"));
    }

    private Detail detail(StudentResume r) {
        JsonNode report = r.getAtsReport() == null ? null : parse(r.getAtsReport());
        return new Detail(r.getId(), r.getTitle(), r.getTemplateKey(), parse(r.getTheme()), parse(r.getData()), r.getAtsScore(), report, r.getAtsCheckedAt(),
                r.getCreatedAt(), r.getUpdatedAt());
    }

    private JsonNode parse(String s) {
        try {
            return json.readTree(s);
        } catch (JsonProcessingException e) {
            throw new DomainException("This resume could not be read", HttpStatus.INTERNAL_SERVER_ERROR, "RESUME_CORRUPT");
        }
    }

    private String write(JsonNode n) {
        try {
            String s = json.writeValueAsString(n);
            if (s.length() > MAX_JSON) throw new DomainException("This resume is too large", HttpStatus.PAYLOAD_TOO_LARGE, "RESUME_TOO_LARGE");
            return s;
        } catch (JsonProcessingException e) {
            throw new DomainException("Invalid resume data", HttpStatus.BAD_REQUEST, "RESUME_INVALID");
        }
    }

    private static JsonNode requireObject(JsonNode n, String what) {
        if (n == null || !n.isObject()) throw new DomainException("Invalid resume " + what, HttpStatus.BAD_REQUEST, "RESUME_INVALID");
        return n;
    }

    private static String checkHtml(String html) {
        if (html == null || html.isBlank() || !html.contains("rs-page")) throw new DomainException("No resume pages were sent", HttpStatus.BAD_REQUEST, "RESUME_HTML_EMPTY");
        if (html.length() > MAX_HTML) throw new DomainException("This resume is too large to print", HttpStatus.PAYLOAD_TOO_LARGE, "RESUME_TOO_LARGE");
        return html;
    }

    private static final Set<String> TEMPLATES = Set.of("classic", "modern", "minimal", "professional", "compact");

    private static String template(String key) {
        String k = key == null ? "classic" : key.trim().toLowerCase(Locale.ROOT);
        if (!TEMPLATES.contains(k)) throw new DomainException("Unknown template", HttpStatus.BAD_REQUEST, "RESUME_TEMPLATE");
        return k;
    }

    private static String cleanTitle(String t) {
        String s = t == null ? "" : t.trim();
        if (s.isEmpty()) s = "My resume";
        return s.length() > 120 ? s.substring(0, 120) : s;
    }

    private static String clip(String s, int max) {
        String t = s == null ? "" : s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static byte[] bytes(MultipartFile f) {
        if (f == null || f.isEmpty()) throw new DomainException("Choose a PDF file", HttpStatus.BAD_REQUEST, "RESUME_FILE");
        if (f.getSize() > 5 * 1024 * 1024) throw new DomainException("The PDF is larger than 5 MB", HttpStatus.PAYLOAD_TOO_LARGE, "RESUME_FILE");
        try (InputStream in = f.getInputStream()) {
            byte[] b = in.readAllBytes();
            if (b.length < 5 || b[0] != '%' || b[1] != 'P' || b[2] != 'D' || b[3] != 'F') throw new DomainException("This file is not a PDF", HttpStatus.BAD_REQUEST, "RESUME_FILE");
            return b;
        } catch (IOException e) {
            throw new DomainException("The file could not be read", HttpStatus.BAD_REQUEST, "RESUME_FILE");
        }
    }

    /** A PDF made on the server, handed to the document locker as if it had been uploaded. */
    static final class BytesFile implements MultipartFile {
        private final String name, type;
        private final byte[] bytes;

        BytesFile(String name, String type, byte[] bytes) { this.name = name; this.type = type; this.bytes = bytes; }

        @Override public String getName() { return "file"; }
        @Override public String getOriginalFilename() { return name; }
        @Override public String getContentType() { return type; }
        @Override public boolean isEmpty() { return bytes.length == 0; }
        @Override public long getSize() { return bytes.length; }
        @Override public byte[] getBytes() { return bytes; }
        @Override public InputStream getInputStream() { return new java.io.ByteArrayInputStream(bytes); }
        @Override public void transferTo(java.io.File dest) throws IOException { java.nio.file.Files.write(dest.toPath(), bytes); }
    }
}
