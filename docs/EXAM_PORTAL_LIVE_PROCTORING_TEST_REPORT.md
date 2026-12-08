# Examination portal: live proctoring, scale, design and CRUD, with the test report

Branch `feature/college-portal`, not committed yet. Everything was tested on a separate test stack (backend `:8092`, frontend `:4700`, MySQL container `:33308`); the dev servers and the older test stack were not touched.

## 1. What changed

### Backend
| Change | Where |
|---|---|
| Control-room board `GET /api/v1/exam/live/board?cells=true\|false`: every paper on now, one small cell per student, counts per paper and department, events per minute, time left, a "needs a look" list and the latest events. A few SQL queries, a 4 s cache shared by everyone watching. Head, coordinator and dean see all departments; an HOD only their own (filtered by department id in SQL); teachers, students and the placement cell are refused. | `exam/application/ExamLiveService.java`, `exam/web/ExamCycleController.java` |
| Timer sweeper: every 30 s, attempts past their deadline (+30 s grace) are submitted with the answers saved so far, each in its own transaction. Before, an attempt was closed only when the student's own browser opened it again, so a student whose computer died stayed "writing" for ever and blocked locking the marks and releasing the results. | `student/prep/application/ExpiredAttemptSweeper.java`, `PrepService.closeIfExpired`, `PrepAttemptRepository.openIdsPastDeadline` |
| The three background jobs of the exam flow (reminders, "exam is live" notice, sweeper) take their first delay from configuration too (defaults unchanged). The test profile pushes them out, which removes an order-dependent failure in `ExamNoticesSeatingIT` (a scheduled reminder run fired in the middle of a long suite). | `ExamReminderService`, `TestNotifier`, `ExpiredAttemptSweeper`, `src/test/resources/application-test.yml` |
| Departments from the examination portal: `GET /exam/departments/manage`, `POST /exam/departments`, `PUT` and `DELETE /exam/departments/{id}`. Head and coordinator only. They write the **same** `college_branches` rows the placement cell edits in Settings, Branches & batches, so there is one list and no copy that can drift; a change shows in both portals at once. | `exam/application/ExamSetupService.java`, `exam/web/ExamController.java`, `exam/domain/ExamModel.java` |
| One "is this department still used" check for both portals: students, exam sections, subjects, papers, notices, examination staff, placement drives, placement tests and placement team scopes. A department in use is refused with what uses it. This also fixes the placement portal: it checked only students, so deleting a branch that exam sections used failed with a database error (500), and a branch named in a drive or a team scope was left dangling. | `college/application/BranchUsage.java`, `college/application/SettingsService.java` |
| Year of study that is right for every kind of course. `AcademicYear` now decides the course length in this order: the length the examination office set for the student (lateral entry), a length written in the degree text ("5 year", "(5 yrs)"), the well-known degrees (integrated, B.Arch, 5 year law and MBBS = 5; Pharm.D = 6; MBA, M.Tech, MCA, M.Sc, PGDM = 2; PG diploma = 1; diploma, BCA, B.Sc, B.Com, BBA, LLB = 3), else 4. It also fixes an old mistake: a degree written out in full ("Bachelor of Technology") was counted as 3 years because it starts with "ba". The month the academic year starts in is a setting (June by default). | `exam/application/AcademicYear.java` (the placement portal does not call it) |
| New data, all in the examination portal's own tables: `campus_exam_student_profile.course_years` (nullable) and `campus_exam_settings` (the month). `POST /exam/students/assign` also sets or clears the course length; `GET/PUT /exam/settings`. The placement cell's student record is not touched. | `V61__exam_course_length_and_settings.sql`, `ExamSetupService`, `ExamController`, `ExamModel` |
| The live board's cells carry the batch, the year of study, the final-year flag and the programme (the degree as written); the board lists the programmes. | `ExamLiveService` |

### Frontend (examination portal only)
| Change | Where |
|---|---|
| "Live proctoring" page (menu for head, coordinator, dean, HOD): stat tiles, a canvas map with one square per student (1500 fit on one laptop screen in full screen), charts (whole exam, events per minute, departments, time left), "needs a look", a searchable table of every student, full screen, its own light / dark switch, optional sound and desktop alerts. | `pages/exam-live.ts`, `pages/live/*` |
| A new look for the whole portal, following the `frontend-design` skill: an examination office register. Flat white sheets with hairline rules, one typeface (Public Sans, loaded only when the portal opens), sentence-case labels, plum for the portal's actions and red ink for what needs a person (to mark, absent, flagged). The grid-and-glow background, gradient banner and buttons, per-page slide-in and card hover-lift are gone. Scoped to the examination portal; the other portals are unchanged. | `layout/exam-accent.scss`, `layout/exam-shell.ts`, `exam.scss`, `pages/exam-home.ts`, `styles.scss` (the confirm dialog) |
| Scale: the paper page (students and marks) and the seating page show 50 rows a page with search (they rendered every student); the registered list of an elective has search and pages. The student list already paged on the server. | `pages/exam-paper.ts`, `pages/exam-seating.ts`, `pages/exam-subjects.ts` (reusing `shared/ui/pager`) |
| CRUD gaps closed: edit an exam round (draft), take a student who has not started off a paper. The HOD's paper page says "Answers" instead of "Mark" (read only). | `pages/exam-cycle.ts`, `pages/exam-paper.ts`, `exam.service.ts` |
| Live proctoring: **year of study and programme filters**. A "Year" row of chips (1st year ... 5th year, Final year, Passed out; only the years that exist, each with its count, and a tooltip naming the batches and degrees in it) and a Programme list (B.Tech, MBA, Integrated M.Tech ...; only when there is more than one). They combine with paper and department, and filter the tiles, map, charts, "Needs a look", events and the student table together; the paper chips narrow to the papers of that year. A Years chart (like Departments; click a bar to choose that year). Final year gathers the last year of every course (4th year B.Tech, 2nd year MBA, 5th year integrated). | `pages/exam-live.ts`, `pages/live/live-charts.ts` |
| Students page: "Set course length to" (1-6 years, or back to what the degree says), a pencil on a student whose length was set by hand, the course length in the year badge's tooltip, and "The academic year starts in [month]" (read only for dean, HOD, teacher). | `pages/exam-students.ts` |
| Sections and Classes merged: one Sections page creates, renames and deletes sections, chooses each class teacher and opens a class's electives. The menu lost "Classes" and follows the order of the work (Sections, Students, Subjects, Labs). `/exam/classes` redirects to Sections; the electives page `/exam/classes/:id` is unchanged. A class teacher of a section outside their own department still sees that class (the page joins both lists). Checked for head, dean, HOD and a class teacher: 27 / 27. | `pages/exam-sections.ts`, `app.routes.ts`, `pages/exam-class.ts` (back link); `pages/exam-classes.ts` removed |
| Departments page (menu: Set up, first item; Home step 1 links to it): add, rename, delete with the reason when in use, and the students, sections and subjects of each department. HOD reads only their own; teachers do not see it. Checked in the browser with the placement portal: 21 / 21 (added here, shown there with the new name; deleted here, gone there). | `pages/exam-departments.ts`, `layout/exam-shell.ts`, `pages/exam-home.ts`, `app.routes.ts` |
| "How it works" button in the header: a guide that explains every menu item the person can see, who can change it, and the order to set up in. Each row opens its page. | `layout/exam-shell.ts` |

### What was already in the working tree before this work (reviewed, kept)
The login pages link to "Choose your portal" instead of listing the other portals; the examination colours moved from bright violet to a muted plum. Reviewed: no logic change, nothing broken. One mistake fixed: `--bs-primary-rgb` and the link colour channels still held the old violet; the new theme sets them to the plum.

## 2. Who can add, edit and delete what
| Thing | Add | Edit | Delete | Who |
|---|---|---|---|---|
| Staff | yes | yes (role, departments, designation, new password) | take away access / give it back (kept for the audit trail) | head |
| Departments | yes | yes (code, name) | yes, only when nothing uses it (the reason is shown); the same list as the placement cell | head, coordinator |
| Sections, subjects, labs | yes | yes (rename, edit) | yes (a section with students, a lab with seats, are refused) | head, coordinator |
| Exam rounds | yes | yes (draft) | yes (draft); published rounds are withdrawn first | head, coordinator |
| Papers | yes | yes | yes | head, coordinator; the subject's teacher uploads |
| Students on a paper | yes | — | yes, until the student starts | head, coordinator |
| Notices | yes | no, on purpose: a notice is already delivered and counted as read | yes | head, coordinator |
| Marks | teacher of the subject, head, coordinator | until locked | — | lock / release: head, coordinator |
Dean and HOD are read-only everywhere; students still come from the placement cell (the examination portal sets their section and semester). Adding students from the examination portal is the next step. Every rule is enforced by the server; the pages only hide what a role cannot do.

## 3. Tests
| Check | Result |
|---|---|
| Backend test suite (Testcontainers, every module) | **345 / 345** (335 before + 10 new: `ExamLiveBoardIT`, `ExamDepartmentsIT`, `ExamCourseYearsIT` (2), `AcademicYearTest` (+5: every kind of degree, a length in the text, a length set for the student, every kind of course today, every month the academic year can start in), `ExamsIT.anAttemptNobodySubmitsIsClosedByTheTimer`) |
| Frontend unit tests | **79 / 79** |
| Production build | passes. The initial-bundle budget warning was already there on the last commit (700.55 kB); now 700.96 kB |
| API end-to-end, 5 departments, 40 students, 8 behaviours, every role, positive and negative cases (`scripts/e2e_exam_live_test.py`) | **386 / 386** on the final backend (run again after the Departments change) |
| Every role in the browser on the 2000-student college (head, coordinator, dean, HOD, teacher): menu exactly the role's items, every page opens with no error, write controls only where the role may change something, guide lists only the role's items | **137 / 137**. A server-side read check for every role and page found one gap, fixed: a teacher could read `/departments/manage` (placement counts); now 403 (`ExamDepartmentsIT` checks it) |
| Year of study across programmes (`scripts/e2e_exam_years_test.py`): one college with B.Tech (5 batches, one passed out), integrated M.Tech, MBA, B.Arch and 20 lateral-entry students, 640 students, 14 papers, writing together. Every student's batch, year and final-year flag on the board against the rule written again in the script; the Students page; the HOD of MBA | **API 10 / 10, browser 48 / 48**: all 640 students match; the filters, combinations (MBA + 2nd year, IT + 2nd year = batch + lateral entry, integrated + final year), the Years chart, full screen, HOD, read-only roles, the month saved and kept after a reload |
| Browser: Sections + classes merged (head, dean, HOD, class teacher) / Departments with the placement portal | **27 / 27** / **21 / 21** |
| Scale, 1500 students writing at once (`scripts/e2e_exam_scale_test.py --students 1500`) | **12 / 12**: board totals equal the database while 1400 write, HOD CSE sees exactly 300, teacher and student refused, everyone closed by the sweeper after the window. Board with cells: median 31 ms, p95 39 ms, 246 KB; summary only: median 4 ms |
| Load, correctness and isolation: **2500 students of two colleges at once** (`scripts/e2e_exam_load_test.py`): start burst, 5 minutes of autosaves (73,672 saves), boards refreshing, submit burst | **9 / 9**, no failed request. All 2500 started in 5.6 s and submitted in 3.0 s (200 in parallel). p95: start 314 ms, submit 393 ms, autosave 17 ms, head board 68 ms. Every one of the 2500 scores equals what the student answered; each student gets only their own attempt; neither college's board ever held a student of the other; cross-college start, attempt and monitor refused. Single laptop, DB pool 20 |
| Browser walkthrough on the 1500-student college (head, HOD, teacher, student) | **42 / 42** steps (head: staff, sections, subjects, labs, students, rounds, notices add / edit / delete; live board, full screen, paper and seating at 300 rows; HOD read-only; teacher menu; lock, release; student result). No JavaScript error. Video: `~/proveyu-test-stack/live/final/proveyu-exam-portal-final-walkthrough.webm` (4:33) |

Negative cases covered by the API run: every role doing what it must not; wrong academic year; windows that end before they start, are too long or too short; broken or empty test files; approving what nobody uploaded; publishing with papers missing; starting before, after, in another department, in another college, without signing in; a second attempt; changing answers after submit; another student's attempt, answers, proctor events and result; camera events when camera proctoring is off; marks above the maximum, negative or on a choice question; marking after the lock; releasing before the lock; an HOD opening another department's monitor or screenshot.

## 4. Findings
| # | Severity | Finding | Status |
|---|---|---|---|
| 1 | High | An attempt nobody submits was never closed (blocked lock and release) | Fixed (sweeper) and covered by a test |
| 2 | Medium | Order-dependent failure in `ExamNoticesSeatingIT` (scheduled job raced the test) | Fixed (configurable first delay, pushed out in tests) |
| 3 | Medium | The live page showed "connection lost" for a 403, and an error toast on every refresh | Fixed (own message, silent polling) |
| 4 | Medium | The paper and seating pages rendered every student (1500 rows) | Fixed (pages of 50 with search) |
| 5 | Low | HOD saw a "Mark" button they cannot use | Fixed ("Answers") |
| 6 | Low | Theme: old violet left in the colour channels; the confirm dialog stayed Bootstrap blue | Fixed |
| 6b | Medium | A degree written out in full ("Bachelor of Technology") was counted as a 3 year course, so a B.Tech student was shown a year too early; B.Arch, integrated and 5 year law courses were counted as 3 or 4 | Fixed (`AcademicYear`, covered by 5 new unit tests) |
| 7 | Low | Submitting a submitted exam answers 200 instead of 409 (the score does not change) | Open |
| 8 | Low | Scheduling the same subject twice for the same students is caught only by the publish check | Open (allowed on purpose for shifts; an early warning would help) |
| 9 | Note | Each board refresh with cells is ~250 KB for 1500 students (uncompressed) | Turning on HTTP compression on the server would cut it about 5x |

## 5. Next step, not done
The placement cell's side of the course length: a Programmes list in the placement Settings, the degree chosen from it in the student form and the Excel import, and a review list of degrees nobody could recognise. Until then the length comes from the degree text (now far more complete), and the examination office can set it for any student. Nothing in the placement portal was changed for this work. The Students page of the examination portal has no Year filter (it is paged on the server); the live board has it.

## 6. Not covered
* Real face and voice detection: the browser camera is Chrome's fake device; camera and voice events were sent to the server, which tests storing, counting and showing them.
* Live video of students is not part of the product (proctoring is events and snapshots).
* Marking 1300 written answers was done through the API, not by clicking.

## Programmes list and Students-page year filter (added later)

**What changed**
- Placement Settings → Branches & batches → **Programmes**: the college's degrees and their length (B.Tech 4, MBA 2, B.Arch 5...). "Add all" takes every degree already written on students with the length the rules suggest. A programme that students use cannot be renamed or deleted; its length can change. Table `college_programmes` (V62, additive, students untouched).
- Student form: degree is chosen from the list (free text still allowed). Import preview names degrees that are not in the list (only when the college keeps a list); students are imported either way.
- Course length order: length set for the student in the exam portal, then the programme list, then the degree text rules, then 4. The live board and the Students page use the same order.
- Exam portal **Students**: Year chips (1st…8th, Final year, Passed out) with counts, and a Programme dropdown; filtering is on the server and works with paging and "Select all that match". New `GET /exam/students/summary`; `GET /exam/students` takes `year` and `programme`.

**Verification**
- Backend: 349 tests, 0 failures (345 before + `ProgrammesIT` 4 + 1 unit case). Frontend unit tests 79/79, production build OK.
- API suites on the test stack, before vs after: identical results. The failures that remain were there before the change: payments not configured (concurrent test), no code-ground bank published, seed-data drift in the CXO final / off-campus / college-prep checks. `three_colleges` and `two_interviews` each failed once while another test was running at the same time (dashboard totals; a speech-to-text spelling) and pass when run again. Mock test with code runner 28/28, AI interviews 70/70, CXO accuracy 389/389 against the database.
- Browser, 640 students with mixed programmes: every Year chip count, filtered list total and Programme count equals the independently computed value; Programmes settings, suggested lengths, student counts and the degree list on the student form are correct. All 5 exam roles pass their sweeps (menu, read/write rights, no errors). Sweep of 14 accounts over 152 pages: no errors except the known code-ground 404 on the test stack (no bank); admin portal 17/17 pages.

---

## Round extras, invigilator duty, messages, crash recovery and result sheet

**What was added (nothing existing was changed in behaviour):**

| Area | What it does | Who |
|---|---|---|
| Late students | After a round is published, a student who joins is found; one button adds them to the papers not yet ended and tells them. Banner on the round page and on Home. | Head, coordinator |
| Hall ticket | One PDF for a round (all, or by department / section / student); a student downloads their own (seat shown only after seats are sent). | Staff / student |
| Lock all / release all | Locks every paper whose marks are ready; skipped papers come back with the reason. | Head, coordinator |
| Home "Today's work" | Papers today (running / later / ended), papers to lock, waiting approval, students without a section, unpublished rounds, late students. Shown only when there is something to do. | Everyone (scoped by department) |
| Invigilator duty | Head / coordinator put 1-4 people in a lab for a shift; nobody can be in two labs at once; "same for another shift" copies a shift; the person is told. | Head, coordinator (dean reads) |
| My duty + roll call | The person on duty sees their lab, who is with them, the papers and the seated students, marks Present / Absent (opens 30 min before the shift), sees who is writing or has submitted, and asks for help. No live proctoring. | Anyone put on duty |
| Messages | One inbox: written messages, help requests, "please check this student", automatic alerts, replies in a thread, unread badge. Head / coordinator write to anyone, a role or chosen people; dean, HOD, teacher write to the head and coordinators only. | Everyone |
| Ask to check | From a student's row on the paper page: the people on duty in that student's lab get a message with seat and note. | Head, coordinator |
| Open again | A closed attempt (crash, power cut, submitted by mistake or by a tab-switch limit) is opened again with chosen minutes, answers kept; tab switches before it stop counting. Not after marks are locked. Audited. | Head, coordinator |
| Result sheet | The whole round in one Excel or PDF sheet: row per student, column per subject, AB for absent, total. | Head, coordinator, dean, HOD (own departments) |

Migration `V63__exam_duties_messages_reopen.sql` (new tables only, plus one column on `prep_attempts` with default 0).

**Automated tests**

| Test | Result |
|---|---|
| Backend, whole suite (`mvn test`) | 355 tests, 0 failures (before the isolation test below was added) |
| `ExamRoundExtrasIT` | late students, hall tickets (staff and student), lock-all, home to-do, permissions |
| `ExamTeamIT` (2 tests) | duty rules (limit of four, clash, copy, remove, scope), roll call, ask-to-check, help and replies, who may write to whom, open again, result sheet (Excel read back, PDF), two colleges kept apart, student cannot use staff endpoints |
| Browser: `team_ui.js` | 59 checks, one video per role (student, invigilator, head, coordinator, dean, HOD) |
| Browser: `role_sweep.js` | 7 role/duty combinations, every page opens, no JavaScript error, write controls match rights, guide matches menu |

Videos: `~/proveyu-test-stack/live/videos/{student,invigilator,head,coordinator,dean,hod}.webm` (captions are drawn on screen).

**Rules worth knowing**
- Invigilators are ordinary staff (usually teachers) with a duty; "My duty" appears in their menu only when they have one.
- Roll call is a record for the room; it does not stop a student from starting.
- "Open again" does not undo evidence: the proctoring log keeps every earlier event.

## Live board: only the exam that is live, and the record of past exams

**Problem.** With two shifts in one day the board showed both papers (a paper was on the board from 30 minutes before its start to an hour after its end), so the counts of shift 1 and shift 2 were mixed.

**Change.** `GET /api/v1/exam/live/board` takes `scope`: `live` (default; started and not over, or somebody still writing), `all` (the old window), or a paper id (the record of that paper whatever its phase). The answer has two new fields, `scope` and `slots` (papers about to start or just over, listed beside the board, not counted in it). New `GET /api/v1/exam/live/papers` lists the papers that have started, newest first. No database change; the old fields are untouched. An HOD still sees only the papers and students of the own department.

**Screen.** A strip above the board: `Live now | Past exams`, the next paper (`Next ENG501 12:00-12:20`) and a link to show the papers around this time. `Past exams` has a picker; a picked paper opens as a read-only record (banner, no refresh). The board itself (tiles, map, charts, Needs a look, full screen) is unchanged.

**Tests.** `ExamLiveBoardIT` (new test: live paper only, next paper in `slots`, `scope=all`, `scope=<paper>`, past-paper list, HOD cannot open another department's paper, bad scope 400, teacher 403); `exam-live-scope.spec.ts` (3). Backend 357/357, `ng test` 82/82. Browser (`live_scope_ui.js`, 13 checks): nothing on the board when no exam is live, the picker lists both ended papers, ENG701 record shows 503 students and ENG501 497, a flagged student opens, an HOD sees only CSE (72), no JS or 5xx error.
