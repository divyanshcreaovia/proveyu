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

### Frontend (examination portal only)
| Change | Where |
|---|---|
| "Live proctoring" page (menu for head, coordinator, dean, HOD): stat tiles, a canvas map with one square per student (1500 fit on one laptop screen in full screen), charts (whole exam, events per minute, departments, time left), "needs a look", a searchable table of every student, full screen, its own light / dark switch, optional sound and desktop alerts. | `pages/exam-live.ts`, `pages/live/*` |
| A new look for the whole portal, following the `frontend-design` skill: an examination office register. Flat white sheets with hairline rules, one typeface (Public Sans, loaded only when the portal opens), sentence-case labels, plum for the portal's actions and red ink for what needs a person (to mark, absent, flagged). The grid-and-glow background, gradient banner and buttons, per-page slide-in and card hover-lift are gone. Scoped to the examination portal; the other portals are unchanged. | `layout/exam-accent.scss`, `layout/exam-shell.ts`, `exam.scss`, `pages/exam-home.ts`, `styles.scss` (the confirm dialog) |
| Scale: the paper page (students and marks) and the seating page show 50 rows a page with search (they rendered every student); the registered list of an elective has search and pages. The student list already paged on the server. | `pages/exam-paper.ts`, `pages/exam-seating.ts`, `pages/exam-subjects.ts` (reusing `shared/ui/pager`) |
| CRUD gaps closed: edit an exam round (draft), take a student who has not started off a paper. The HOD's paper page says "Answers" instead of "Mark" (read only). | `pages/exam-cycle.ts`, `pages/exam-paper.ts`, `exam.service.ts` |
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
| Backend test suite (Testcontainers, every module) | **338 / 338** (re-run after the last change; 335 before + 3 new: `ExamLiveBoardIT`, `ExamDepartmentsIT`, `ExamsIT.anAttemptNobodySubmitsIsClosedByTheTimer`) |
| Frontend unit tests | **79 / 79** |
| Production build | passes. The initial-bundle budget warning was already there on the last commit (700.55 kB); now 700.96 kB |
| API end-to-end, 5 departments, 40 students, 8 behaviours, every role, positive and negative cases (`scripts/e2e_exam_live_test.py`) | **386 / 386** on the final backend (run again after the Departments change) |
| Every role in the browser on the 2000-student college (head, coordinator, dean, HOD, teacher): menu exactly the role's items, every page opens with no error, write controls only where the role may change something, guide lists only the role's items | **137 / 137**. A server-side read check for every role and page found one gap, fixed: a teacher could read `/departments/manage` (placement counts); now 403 (`ExamDepartmentsIT` checks it) |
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
| 7 | Low | Submitting a submitted exam answers 200 instead of 409 (the score does not change) | Open |
| 8 | Low | Scheduling the same subject twice for the same students is caught only by the publish check | Open (allowed on purpose for shifts; an early warning would help) |
| 9 | Note | Each board refresh with cells is ~250 KB for 1500 students (uncompressed) | Turning on HTTP compression on the server would cut it about 5x |

## 5. Not covered
* Real face and voice detection: the browser camera is Chrome's fake device; camera and voice events were sent to the server, which tests storing, counting and showing them.
* Live video of students is not part of the product (proctoring is events and snapshots).
* Marking 1300 written answers was done through the API, not by clicking.
