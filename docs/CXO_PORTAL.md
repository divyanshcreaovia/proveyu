# Leadership (CXO) portal: how a question becomes numbers

A CXO types a question; the AI (or, without an AI key, a keyword planner) only **picks** metrics from a fixed catalog.
All SQL is written once in `MetricCatalog`; filters are bind parameters; the college always comes from the signed-in account.

## Years (what the dashboard may show)

The years named in the question are read by `ScopeEnforcer` (code, not the model) and applied to every plan.

| Question | What is shown |
|---|---|
| no year ("placement overview") | the plan as it is (all batches; trends = last 12 months) |
| one year ("2025", "placement in 2026") | that year only. Student numbers (placed, offers, applications, tests...) = the **batch graduating that year**; numbers with only a date (drives, interviews, announcements) = that **calendar year**. Numbers tied to neither (the recruiter list) are left out |
| a year the college has no batch for ("2024") | **nothing**: KPIs show "–", charts "No data". A note names the batches on record |
| several years ("2024 vs 2026", "2023 to 2025", "since 2024") | one chart per metric with exactly those years side by side; a year with no batch is not drawn (the note says so) |
| "all years", "year on year", "batch wise" | every batch on record side by side |
| "2026 vs last year" | 2025 and 2026 side by side |

A KPI for a batch shows the change against the previous batch (when it exists); a calendar-year KPI against the previous year.

## Dates (a period between two days)

`DateRanges` (code, not the model) reads dates written the usual Indian ways and applies them to every plan, AI or keywords:
"between 1 Jan 2026 and 31 Oct 2026", "15/09/2026 to 30/11/2026" (day first), "2026-09-15", "March 2026", "Jan to June 2026",
"1 march se 30 june 2026 tak", "since 1 Aug 2026", "before Sept 2026", "August 2026 ke baad", "1 sep 2026 se pehle".

- The year inside a date is part of the date, never a batch: "batch 2027 offers between 1 Jan 2026 and 31 Oct 2026" is batch 2027,
  offers dated in that period (not "2026 vs 2027").
- Each number counts by its own date: offers by offer date, applications by the day made, drives / tests / interviews by their day.
  "Placed" in a period = students whose first accepted offer falls in it (`new_placements`).
- Numbers not kept by date (students on the roll, placement rate, unplaced, CGPA) are left out of a dated question, never shown as
  all-time totals; when nothing else is asked, the answer says so.
- The title and a note name the period. An end date of exactly today is left open (rolling "last 30 days"); any other end is kept as written.
- A month alone without a year ("march placements") is not read as a date.

## Metrics

Placement and students, offers and CTC (average, highest, lowest, bands, companies that hired), drives, applications and funnel,
selection rounds, interviews, recruiters, mock tests, AI interviews, off-campus, announcements, proctoring, average CGPA, and
offer decisions (accepted / declined / open), and **Code ground** (`code_submissions`, `code_accept_rate`, `code_active_coders`,
`code_problems_solved` with top coders, `code_guides_read`, `code_guide_readers`).

**Campus examinations (V56 to V63), 32 metrics**, defined in `MetricCatalog.examMetrics()` and in `CXO_DEFINITIONS.md`:
rounds and papers (`exam_cycles`, `exam_papers`, `exam_paper_approval_rate`, `exam_marks_locked_rate`, `exam_seats_told_rate`, `exam_reminders_sent`),
students and exams (`exam_registrations`, `exam_students_examined`, `exam_appearance_rate`, `exam_papers_written`, `exam_avg_score`, `exam_rollcall`,
`exam_attendance_rate`), labs, seats and duties (`exam_seats_allotted`, `exam_labs`, `exam_lab_capacity`, `exam_duties`, `exam_invigilators`),
notices and messages (`exam_notices`, `exam_notice_read_rate`, `exam_messages`, `exam_message_read_rate`), staff, subjects, sections (`exam_staff`,
`exam_subjects`, `exam_sections`, `exam_class_teacher_coverage`, `exam_students_in_sections`), electives (`exam_elective_registrations`,
`exam_registration_changes`) and programmes (`programmes`, `programme_course_years`, `students_by_programme`).
They follow the same year rule as the placement numbers (student rows take the batch, dated rows the calendar year, staff / labs / programmes no year), take the
student filters (gender, CGPA...) where their rows are students, and have no pass rate because the data has no pass mark.
The keyword planner reaches them through the topic `exams` (`DashboardPlanner.exams`): its words (exam cycle, sessional, roll call, invigilator, seats, elective,
class teacher, programme, ...) take the question away from the placement tests, notices and rounds, which keep theirs ("mock test", "announcement", "selection
round"). "Attendance" and "teachers" are answered when the question is about exams and still refused (not recorded) when it is about classes.

**The wider set (61 more metrics)**, defined in `MetricCatalog.moreMetrics()` / `examExtras()` and in `CXO_DEFINITIONS.md`: after an offer is made
(`offer_joining_rate`, `offer_joining_days`, `offer_letter_rate`), drives (`avg_drive_stipend`, `drives_with_bond`, `avg_bond_months`), **who could apply**
(`drive_eligible_students`, `drive_apply_rate`, `drive_not_applied`, `eligibility_overrides`, `application_withdrawal_rate`, `apply_days_before_deadline`), interviews
(`interview_reschedule_rate`, `interview_no_show_rate`, `interview_reminder_rate`, `interview_technical_rating`, `interview_communication_rating`,
`interview_attitude_rating`), companies (`new_companies`, `mou_expiring_soon`, `follow_ups_overdue`, `company_contact_coverage`, `repeat_companies`, `company_rating`,
`company_feedback_count`), documents (`documents_verify_days`, `documents_pending_over_week`), tests and Code ground (`test_auto_submits`, `attempts_with_extra_time`,
`test_reviews_pending`, `college_tests`, `test_results_released_rate`, `test_participation_rate`, `code_practice_days`), AI practice (`ai_interview_completion_rate`,
`ai_readiness`, `ai_voice_answer_rate`, `ai_speaking_pace`, `interview_purchases`, `interview_purchase_amount`), off-campus NOC (`noc_requests`, `noc_approval_rate`,
`noc_decision_days`), the placement team and its activity (`team_members`, `team_inactive_members`, `team_invites`, `audit_events`, `import_jobs`, `import_error_rate`,
`scheduled_reports`, `college_storage_mb`, `support_tickets`, `support_reply_hours`), students needing attention (`at_risk_students`, `linkedin_github_rate`) and
more examination numbers (`exam_proctoring_setup`, `exam_paper_approval_hours`, `exam_duty_hours`, `exam_lab_utilisation`, `exam_notices_with_files_rate`,
`exam_message_read_hours`). Existing numbers also gained splits: students by `DEGREE`, `GAP` (gap years) and `ENGAGEMENT` (tests / Code ground / both / neither, so
"placement rate by engagement" works); offers and applications by `DRIVE`; applications by `SOURCE`; drives by `MODE` and `LOCATION`; interviews by `MODE` and `PANEL`;
companies by `INDUSTRY` and `LOCATION`; tests by `MODE`; AI interviews by `SOURCE`; off-campus applications by `TYPE` and `MODE`; exam papers written by `SCORE_BAND`.
The keyword planner reaches them through the ordered list `DashboardPlanner.MORE` (the first entry whose words appear answers; "branch scorecard" /
"compare branches" builds a six-chart branch comparison). Typing "offer" is read as "offers" by its typo reader, so those phrases are compared on the singular.

Splits: branch, batch, year, month, company, status, type, tier, package band, CGPA band, test, level, stage, round, language, gender, topic; and for the
examinations exam cycle (`CYCLE`), `SUBJECT`, `LAB`, `SECTION`, `SEMESTER`, staff `ROLE`, `PROGRAMME`, exam `NOTICE`; and `DEGREE`, `GAP`, `DRIVE`, `MODE`,
`LOCATION`, `SOURCE`, `PANEL`, `INDUSTRY`, `REASON`, `READINESS`, `ACTION`, `ACTOR`, `SCORE_BAND`, `PROCTOR`, `ENGAGEMENT`.

## Any college, no code change

Nothing about a college is written in the code. Everything a question is read against comes from that college's own records,
loaded for each request (`SpecSanitizer.CollegeRef.load`):

| Read from the college's records | Used for |
|---|---|
| branch codes **and names** (`college_branches`) | "data science", "Computer Engineering", "BBA" find the branch by its own name or a word only its name has; the common names ("CSE", "mechanical", "E&TC") are a help on top. A code that is also a word ("IT", "ME", "BE") counts only in capitals or as "IT branch" |
| batch years (`college_batches`, students) | years in questions; a year with no batch shows nothing (a note names the batches on record) |
| recruiters (`college_companies`) | "TCS", "Infosys", "L&T", "Persistent" by full name, short name or initials; a short name two recruiters share ("Tata") is never guessed |
| tiers (`college_tiers`) | "dream offers", "super dream companies" |
| Code ground topics | "graphs", "dynamic programming", "trees" |

Gender is read the same however a college typed it ("M", "male", "F", "Female", blank) as Male / Female / Other / Not given.

## Filters: a narrowed question never gets a total

A question can narrow the rows: one recruiter or a few ("TCS offers", "Infosys vs Wipro"), one gender ("girls placed"), levels
("hard problems", "hard AI interviews"), coding topics, languages ("python submissions"), tiers, or a cut-off: CGPA ("CGPA above 7.5",
"8+ CGPA", "between 7 and 8"; 8.0 counts in "8 and above"), package ("offers above 10 LPA", "5 to 8 lpa", "8 lpa se upar"), class 10 / 12
marks ("12th above 80%", "10th below 60"). Also backlogs ("students with backlogs", "no backlogs") and the drive type an offer came from
("internship offers", "PPOs", "pool campus", "full-time" = every type but internship; an offer recorded without a drive is DIRECT).
The matching splits exist too: "backlog wise", "placement by 12th / 10th percentage", "internship vs full time". Rules that keep every
narrowed number exact:

- A filter is applied in SQL as a bound parameter, in the numbers **and** the drill-down (the same WHERE), so the students listed
  behind a filtered number are exactly the ones counted.
- A widget whose metric cannot apply the filter (drives "for girls", recruiters "per branch") is left out; if nothing is left the answer
  says what cannot be narrowed. The query builder refuses such a widget outright, so a total can never be shown under a filtered title.
- Every filtered widget's title names its filter ("Offers · Tata Consultancy Services"); the card shows it as "Only …".
- A recruiter not on record ("offers from Google") is answered with 0 and a note that it is not in the college's records.
- A branch the college does not have ("civil" at a college without one) gets a reply naming the branches on record.
- Something the portal does not record (a student's home city or state, product vs service companies, attendance, fees, faculty,
  alumni, caste) gets a reply saying so, never the nearest total. A saved dashboard whose branch no longer exists shows "no data".
- A split that lists every group (all branches, statuses, tiers, bands) is shown whole: a university with 25 branches sees 25 bars
  (a "top N" asked for still cuts it). A ranking (recruiters, tests, students) shows its top 10 (20 at most) and says "Top 10 of 34".
- With the AI on, the model's filters are kept only when the question names them (it can never narrow numbers nobody asked to
  narrow), the question's branch and filters are applied to every widget it picked, and the exact keyword answer is the floor.

## What a question gets (relevance)

The answer shows what was asked, nothing more and nothing less. The same rules hold for the AI planner and for the keyword planner
used when the AI is off or rate-limited.

| Question | Answer |
|---|---|
| one exact thing ("how many students are placed in 2026", "highest package this year") | that number, plus at most one number that gives it context (placement rate); 1-3 widgets |
| with a split ("branch wise", "which company", "top 5 recruiters", "by topic", "by difficulty") | the number and one chart for that split, limited to the top N asked for |
| a list ("unplaced students in CSE", "top coders in 2027") | the count and the table of students (highest CGPA first / most problems solved first) |
| a filter the catalog cannot apply ("CGPA above 8 and not placed") | the count per CGPA band (8-9, 9 and above) and the list ordered by CGPA |
| a period ("last month", "this week", "today", "last 30 days") | dated numbers for exactly that period; a 0 in that period is the answer, not "no data" |
| broad ("overview", "how is coding practice going", "report") | a full dashboard on **that** subject only: 2-4 numbers and 3-6 charts |
| NAAC / NIRF | the last batches side by side, and a pointer to the Benchmark page |
| greeting, off-topic, one student by name, another college | a short reply and no dashboard (the dashboard already on screen stays); other colleges' data is never shown |

Branch names are understood the way people say them: "CSE", "computer science" and "comp" mean the college's COMP branch, "mechanical" MECH,
"E&TC" EXTC (`BranchNames`). Short codes that are also words ("IT", "CE") count only in capitals or as "IT branch".
Dashboards with up to 3 widgets get their takeaways from the numbers directly (no AI call); bigger ones get AI takeaways that may only
describe the numbers shown.

## Tests

- `ScopeEnforcerTest`: how years, ranges, "since", "all years" and "last year" are read; every topic with one, several and all years.
- `CxoYearScopeIT`: real MySQL with known data: one year, a missing year, several years, calendar years, another college never leaks,
  and every metric × split × filter runs without a database error.
- `DashboardPlannerTest`, `CxoNoticesTest`: planner, titles, notes.
- `CxoMoreFiltersTest`: package, 10th / 12th, backlog and drive-type filters read from questions, applied as bound parameters,
  refused where they cannot apply; things not recorded get a plain reply.
- `CxoGroupsTest`: every branch of a 25-branch university is shown; rankings say "top N of M"; a removed branch shows no data.
- `CxoReportTest`: the NIRF / NAAC page downloads as PowerPoint and PDF.
- `CxoDateRangeTest`: every date format above, open-ended periods, words that are no dates, years inside dates not read as batches,
  batch + period together in rules and AI mode, undated numbers left out.
- `CxoAnyCollegeTest`: a university with its own codes and names (CE = Computer Engineering, CSD, BBA), its own recruiters and
  tiers: branches by name, missing branches, recruiters by initials, one gender / level / cut-off as a filter, the model held to the question.
- `CxoIsolationIT`: also filters on real MySQL counted by hand (genders typed four ways, CGPA bounds, a recruiter not on record = 0)
  and the drill-down of a filtered number.
- `CxoIsolationIT.alphaExamNumbersAreExactlyWhatWeSeeded`: every exam metric with its splits counted by hand from a seeded college (a deleted student, a revoked
  account, an inactive subject, a future paper and a paper without a test are all in the data on purpose); the same college's numbers and student lists must not change
  when other colleges with random exam data exist (every campus exam table is seeded for them).
- `DashboardPlannerTest.rulesCoverTheCampusExaminationPortal`: the exam words reach the exam metrics, the placement ones keep theirs, every split picked is allowed.
- `scripts/verify_cxo_accuracy.py`: every metric × split and every metric × filter it takes, recomputed from raw rows (the exam tables included).

## Beyond dashboards

| Feature | Where | How it works |
|---|---|---|
| **Board report** | Export button on a dashboard (Overview or Saved) | The dashboard on screen with fresh numbers and the AI takeaways, as a PDF or PowerPoint. Lists of student names are left out. `POST /api/v1/cxo/dashboards/export?format=pdf|pptx` |
| **Drill-down** | Click a bar, a slice or a number tile | The students behind it (name, roll no., branch, batch, CGPA, status, placed), up to 200, with a CSV download. Only for numbers counted over students. `POST /api/v1/cxo/drill` |
| **What changed** | `/cxo/changes` | The last 7 / 30 / 90 days against the same length before it: students placed, offers, applications, drives, interviews, packages, tests, code practice, flags; plus the highlights and the companies with offers in the period |
| **Forecast** | `/cxo/forecast` | A batch's placements projected to the end of the year from the pace of the last three 30-day periods: likely, slower and faster. Shows where last year's batch stood at the same date. Marked low confidence when few students were placed recently |
| **Share link** | Share button on a saved dashboard | A read-only link (7 to 180 days) that needs no sign-in. Only a hash of the secret is stored; the link is shown once; it can be switched off; the numbers are live; no student names; never indexed or cached |
| **NIRF / NAAC figures** | `/cxo/benchmark` | Placement outcomes for a batch and the two before it: batch size, placed, % placed, median / average / highest / lowest package (each placed student's best accepted offer), offers, companies, students with several offers, by branch; as a PDF or PowerPoint. Higher studies and entrepreneurship are marked "Not recorded" |
| **How is this calculated** | the **i** button on every widget | The metric's definition and the filters in force (batches, branch, period, split) |

## Regression set

`src/test/resources/cxo/questions.txt` has 196 questions (English and Hinglish) with what each must produce: which years, which metrics, or `EMPTY` for a reply without a dashboard.
`CxoYearScopeIT.theQuestionSetKeepsWorking` plans and runs every one against known data. To cover a new kind of question, add a line and run it.

## Final check across two colleges

`scripts/e2e_cxo_final.py` (test database only) builds the 15 Ask AI questions for the CXO of each of two colleges and compares every widget with SQL
written in the script, compares every drill-down list with the students the database says are behind that number or bar (name, roll no., branch, batch,
CGPA, status, placed), and then tries to reach across: the other college's dashboards, links, labels, injected filters, exports, benchmark, forecast
and changes. It exits non-zero on any mismatch or leak. The second college can be a copy of the first with prefixed names and different numbers.
