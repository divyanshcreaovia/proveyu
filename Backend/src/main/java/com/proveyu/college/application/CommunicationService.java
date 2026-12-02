package com.proveyu.college.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proveyu.auth.domain.User;
import com.proveyu.auth.infrastructure.UserRepository;
import com.proveyu.college.domain.*;
import com.proveyu.college.domain.CollegeEnums.StudentStatus;
import com.proveyu.college.infrastructure.*;
import com.proveyu.college.security.CollegeContext;
import com.proveyu.notification.application.NotificationService;
import com.proveyu.shared.web.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/** Announcements to filtered student groups, global search and chat contact discovery. */
@Service
@RequiredArgsConstructor
public class CommunicationService {

    /**
     * studentIds set (even empty) = "these students only": the other criteria are ignored, and ids of another college or outside the
     * sender's branches never match. null = pick by the other criteria.
     */
    public record AudienceFilter(List<Integer> batchYears, List<UUID> branchIds, List<StudentStatus> statuses, Boolean placed, UUID driveId,
                                 @Size(max = 2000, message = "Choose at most 2000 students at a time") List<UUID> studentIds) {}

    public record AnnouncementRequest(@NotBlank @Size(max = 200) String title, @NotBlank @Size(max = 10000) String body,
                                      @Valid AudienceFilter filter, boolean sendEmail,
                                      Boolean inPortal, Boolean bell) {} // null = yes, as before these choices existed

    public record AnnouncementResponse(UUID id, String title, String body, AudienceFilter filter, int recipientCount, boolean sendEmail,
                                       String createdByName, Instant createdAt, long readCount, boolean inPortal, boolean bell) {}

    public record SearchHit(UUID id, String type, String title, String subtitle) {}

    public record SearchResult(List<SearchHit> students, List<SearchHit> companies, List<SearchHit> drives) {}

    public record ChatContact(UUID userId, String name, String type, String subtitle) {}

    private final AnnouncementRepository announcementRepository;
    private final AnnouncementRecipientRepository recipientRepository;
    private final CollegeStudentRepository studentRepository;
    private final CollegeCompanyRepository companyRepository;
    private final CollegeDriveRepository driveRepository;
    private final CollegeApplicationRepository applicationRepository;
    private final CollegeMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final CollegeDirectory directory;
    private final NotificationService notificationService;
    private final CollegeMailService mailService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<CollegeStudent> audience(CollegeContext ctx, AudienceFilter f) {
        if (f != null && f.studentIds() != null) {
            Set<UUID> chosen = new HashSet<>(f.studentIds());
            return studentRepository.findAllByCollegeIdAndDeletedAtIsNull(ctx.collegeId()).stream()
                    .filter(s -> chosen.contains(s.getId()) && ctx.canAccessBranch(s.getBranchId()))
                    .toList();
        }
        Set<UUID> driveApplicants = f == null || f.driveId() == null ? null : applicationRepository.findAllByCollegeIdAndDriveId(ctx.collegeId(), f.driveId())
                .stream().map(CollegeApplication::getStudentId).collect(Collectors.toSet());
        return studentRepository.findAllByCollegeIdAndDeletedAtIsNull(ctx.collegeId()).stream()
                .filter(s -> ctx.canAccessBranch(s.getBranchId()))
                .filter(s -> f == null || f.batchYears() == null || f.batchYears().isEmpty() || f.batchYears().contains(s.getBatchYear()))
                .filter(s -> f == null || f.branchIds() == null || f.branchIds().isEmpty() || f.branchIds().contains(s.getBranchId()))
                .filter(s -> f == null || f.statuses() == null || f.statuses().isEmpty() || f.statuses().contains(s.getStatus()))
                .filter(s -> f == null || f.placed() == null || (s.getStatus() == StudentStatus.PLACED) == f.placed())
                .filter(s -> driveApplicants == null || driveApplicants.contains(s.getId()))
                .toList();
    }

    @Transactional
    public AnnouncementResponse announce(CollegeContext ctx, AnnouncementRequest r) {
        boolean inPortal = r.inPortal() == null || r.inPortal();
        boolean bell = r.bell() == null || r.bell();
        if (!inPortal && !bell && !r.sendEmail()) {
            throw new com.proveyu.shared.error.DomainException("Choose at least one way to send it", org.springframework.http.HttpStatus.BAD_REQUEST, "NO_CHANNEL");
        }
        List<CollegeStudent> audience = audience(ctx, r.filter());
        if (audience.isEmpty()) {
            throw new com.proveyu.shared.error.DomainException("No students match this audience", org.springframework.http.HttpStatus.BAD_REQUEST, "EMPTY_AUDIENCE");
        }
        String bodyHtml = "<h3>" + HtmlUtils.htmlEscape(r.title()) + "</h3><p>" + HtmlUtils.htmlEscape(r.body()).replace("\n", "<br>") + "</p>";
        Announcement a = announcementRepository.save(Announcement.builder().collegeId(ctx.collegeId()).title(r.title()).body(r.body())
                .filterJson(toStored(r.filter(), inPortal, bell)).recipientCount(audience.size()).sendEmail(r.sendEmail()).createdBy(ctx.userId()).build());
        // inbox rows let students see the announcement in their portal and the college see read counts
        if (inPortal) {
            recipientRepository.saveAll(audience.stream().map(s -> AnnouncementRecipient.builder().collegeId(ctx.collegeId())
                    .announcementId(a.getId()).studentId(s.getId()).build()).toList());
        }
        // with no Announcements page entry the notification is the only place to read it in the app, so it carries the whole text
        String note = r.title() + ": " + (inPortal && r.body().length() > 300 ? r.body().substring(0, 297) + "..." : r.body());
        for (CollegeStudent s : audience) {
            if (bell && s.getUserId() != null) {
                notificationService.notify(s.getUserId(), "ANNOUNCEMENT", note);
            }
            if (r.sendEmail()) {
                mailService.send(ctx.collegeId(), "ANNOUNCEMENT", s.getEmail(), Map.of("studentName", CollegeDirectory.fullName(s),
                        "title", r.title(), "bodyHtml", bodyHtml));
            }
        }
        auditService.log(ctx, "ANNOUNCEMENT_SENT", "ANNOUNCEMENT", a.getId(), "Sent '" + r.title() + "' to " + audience.size() + " student(s)", null);
        return toResponse(a, Map.of(ctx.userId(), ctx.actorName()), Map.of());
    }

    @Transactional(readOnly = true)
    public PageResponse<AnnouncementResponse> announcements(CollegeContext ctx, int page, int size) {
        var result = announcementRepository.findAllByCollegeIdOrderByCreatedAtDesc(ctx.collegeId(), PageRequest.of(Math.max(page, 0), Math.min(size, 100)));
        Map<UUID, String> names = userRepository.findAllByIdIn(result.getContent().stream().map(Announcement::getCreatedBy).filter(Objects::nonNull).toList())
                .stream().collect(Collectors.toMap(User::getId, User::getFullName));
        Map<UUID, Long> reads = new HashMap<>();
        if (!result.getContent().isEmpty()) {
            recipientRepository.readCounts(result.getContent().stream().map(Announcement::getId).toList())
                    .forEach(row -> reads.put((UUID) row[0], (Long) row[1]));
        }
        return PageResponse.of(result, a -> toResponse(a, names, reads));
    }

    @Transactional(readOnly = true)
    public SearchResult search(CollegeContext ctx, String q) {
        if (q == null || q.trim().length() < 2) return new SearchResult(List.of(), List.of(), List.of());
        String n = q.trim().toLowerCase(Locale.ROOT);
        var branches = directory.branches(ctx.collegeId());
        var students = studentRepository.findAllByCollegeIdAndDeletedAtIsNull(ctx.collegeId()).stream()
                .filter(s -> ctx.canAccessBranch(s.getBranchId()))
                .filter(s -> s.getRollNumber().toLowerCase(Locale.ROOT).contains(n) || CollegeDirectory.fullName(s).toLowerCase(Locale.ROOT).contains(n)
                        || s.getEmail().contains(n)).limit(6)
                .map(s -> new SearchHit(s.getId(), "student", CollegeDirectory.fullName(s), s.getRollNumber() + " · "
                        + (s.getBranchId() != null && branches.containsKey(s.getBranchId()) ? branches.get(s.getBranchId()).getCode() : "-") + " · " + s.getBatchYear()))
                .toList();
        var companies = companyRepository.findAllByCollegeIdAndDeletedAtIsNullOrderByNameAsc(ctx.collegeId()).stream()
                .filter(c -> c.getName().toLowerCase(Locale.ROOT).contains(n)).limit(5)
                .map(c -> new SearchHit(c.getId(), "company", c.getName(), Objects.toString(c.getIndustry(), "Company"))).toList();
        var drives = driveRepository.findAllByCollegeIdAndDeletedAtIsNull(ctx.collegeId()).stream()
                .filter(d -> d.getTitle().toLowerCase(Locale.ROOT).contains(n) || d.getRoleTitle().toLowerCase(Locale.ROOT).contains(n)).limit(5)
                .map(d -> new SearchHit(d.getId(), "drive", d.getTitle(), d.getRoleTitle() + " · " + d.getStatus())).toList();
        return new SearchResult(students, companies, drives);
    }

    /** People a college staff member can chat with: own students with accounts, linked recruiters and team mates. */
    @Transactional(readOnly = true)
    public List<ChatContact> chatContacts(CollegeContext ctx, String q) {
        String n = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<ChatContact> out = new ArrayList<>();
        memberRepository.findAllByCollegeIdOrderByCreatedAtAsc(ctx.collegeId()).stream().filter(m -> !m.getUserId().equals(ctx.userId()))
                .forEach(m -> userRepository.findById(m.getUserId()).ifPresent(u -> out.add(new ChatContact(u.getId(), u.getFullName(), "TEAM",
                        m.getRole().name().replace("COLLEGE_", "")))));
        Set<UUID> recruiterIds = companyRepository.findAllByCollegeIdAndDeletedAtIsNullOrderByNameAsc(ctx.collegeId()).stream()
                .map(CollegeCompany::getLinkedRecruiterId).filter(Objects::nonNull).collect(Collectors.toSet());
        userRepository.findAllByIdIn(recruiterIds).forEach(u -> out.add(new ChatContact(u.getId(), u.getFullName(), "RECRUITER", u.getEmail())));
        studentRepository.findAllByCollegeIdAndDeletedAtIsNull(ctx.collegeId()).stream()
                .filter(s -> s.getUserId() != null && ctx.canAccessBranch(s.getBranchId()))
                .filter(s -> n.isEmpty() || CollegeDirectory.fullName(s).toLowerCase(Locale.ROOT).contains(n) || s.getRollNumber().toLowerCase(Locale.ROOT).contains(n))
                .limit(200).forEach(s -> out.add(new ChatContact(s.getUserId(), CollegeDirectory.fullName(s), "STUDENT", s.getRollNumber())));
        return out.stream().filter(c -> n.isEmpty() || c.name().toLowerCase(Locale.ROOT).contains(n) || Objects.toString(c.subtitle(), "").toLowerCase(Locale.ROOT).contains(n)).toList();
    }

    private AnnouncementResponse toResponse(Announcement a, Map<UUID, String> names, Map<UUID, Long> reads) {
        AudienceFilter f = null;
        boolean inPortal = true, bell = true; // announcements sent before the choices existed went to both
        try {
            if (a.getFilterJson() != null) {
                var stored = objectMapper.readTree(a.getFilterJson());
                inPortal = stored.path("inPortal").asBoolean(true);
                bell = stored.path("bell").asBoolean(true);
                f = objectMapper.readerFor(AudienceFilter.class)
                        .without(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).readValue(stored);
            }
        } catch (Exception ignored) {
            // older rows with unreadable filters are shown without filter details
        }
        return new AnnouncementResponse(a.getId(), a.getTitle(), a.getBody(), f, a.getRecipientCount(), a.isSendEmail(),
                names.getOrDefault(a.getCreatedBy(), "-"), a.getCreatedAt(), reads.getOrDefault(a.getId(), 0L), inPortal, bell);
    }

    /** The audience criteria plus the chosen ways of sending, in the one JSON column the table has. */
    private String toStored(AudienceFilter filter, boolean inPortal, boolean bell) {
        var node = filter == null ? objectMapper.createObjectNode() : (com.fasterxml.jackson.databind.node.ObjectNode) objectMapper.valueToTree(filter);
        node.put("inPortal", inPortal);
        node.put("bell", bell);
        return toJson(node);
    }

    private String toJson(Object o) {
        try {
            return o == null ? null : objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            return null;
        }
    }
}
