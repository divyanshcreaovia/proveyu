# Leadership portal: how every number is counted

Read this with your NIRF / NAAC definitions beside you. Where your college counts differently, tell us and the metric is changed in one place
(`MetricCatalog`); the tests then check the new rule everywhere.

## Who is counted
| Term | Rule |
|---|---|
| Student | A row on the college roll that is **not deleted** (any status). A deleted student is counted nowhere, not even in tests, Code ground or documents |
| Eligible | A student whose status is not **DEBARRED** or **OPTED_OUT** |
| Placed | A student with at least one offer whose status is **ACCEPTED** or **JOINED** (any date). A student whose only offer is OFFERED, DECLINED or REVOKED is not placed |
| Unplaced | Eligible and not placed |
| Placement rate | Placed eligible students ÷ eligible students × 100. A placed student who is debarred or opted out is in "Placed students" but not in the rate |
| Gender | As typed by the college, read as Male (M, male, boy), Female (F, female, girl), Not given (blank) or Other |
| CGPA cut-off | On the 10-point CGPA; "above 8" / "8+" means 8 and above (8.0 counts); a range includes both ends |
| 10th / 12th marks | The student's class 10 / 12 percentage as entered; bands Below 60%, 60-70%, 70-80%, 80-90%, 90% and above, Not given; a cut-off includes its end |
| Backlogs | "With backlogs" = active backlogs above 0; "No backlogs" = 0; blank = Not given |

## Offers and packages
| Term | Rule |
|---|---|
| Offer | An offer whose status is OFFERED, ACCEPTED or JOINED (declined and revoked offers are not counted) |
| Package (CTC) | The offer's CTC in lakh per annum. Offers without a package are left out of every package figure |
| Average / highest / lowest / median CTC | Over offers (not students): a student with two offers adds two values. The NIRF page instead uses **each placed student's highest accepted offer** |
| Offer acceptance rate | (ACCEPTED + JOINED) ÷ (ACCEPTED + JOINED + DECLINED); offers still open are not in either side |
| Offer decisions | **Every** offer by status (OFFERED = still open, ACCEPTED, JOINED, DECLINED): the one count that includes declined offers. Answers "how many were accepted or declined" |
| New placements | Students whose **first** accepted/joined offer date falls in the period |
| Students with several offers | Two or more offers with status OFFERED, ACCEPTED or JOINED |
| Package cut-off | On the offer's CTC in LPA; "above 10 LPA" / "10+ LPA" means 10 and above; offers without a package are left out |
| Offer type | The type of the drive the offer came from: ON_CAMPUS, OFF_CAMPUS, POOL, INTERNSHIP, PPO; DIRECT when the offer was recorded without a drive. "Full-time" = every type but INTERNSHIP |

## Years
| Asked about | Meaning of "year 2026" |
|---|---|
| Numbers about students (placed, offers, applications, tests, AI interviews, Code ground...) | The **batch graduating in 2026** (the student's batch year) |
| Numbers that only have a date (drives, interviews, announcements) | The **calendar year** 2026 |
| A year with no batch on record | Nothing is shown; a note says which batches exist |

## Pipeline, tests and practice
| Term | Rule |
|---|---|
| Applications | Applications of non-deleted students to drives; "selection rate" = SELECTED ÷ (SELECTED + REJECTED) |
| Placement funnel | Eligible → applied (not withdrawn) → shortlisted (shortlisted, in process or selected) → selected → placed, each counted in **students** |
| Round pass rate | PASS ÷ (PASS + FAIL); absent, hold and pending results are not in the rate |
| Mock tests | Submitted attempts only; average score = mean of score ÷ max score × 100 over attempts that have a score |
| Proctoring flags | Every flag raised, including on attempts not submitted; "flagged attempts" counts each attempt once |
| AI interviews | Sessions started by the college's students; the average score uses finished sessions that have a report |
| Code ground | Submissions as made (every run of Submit); accepted rate = ACCEPTED ÷ all submissions; active coders = different students with a submission; problems solved = a student and a problem counted once |
| Code ground by topic / level | The topic and level (Easy / Medium / Hard) come from the problem in the bank (`code_ground_problems.spec`: `topicKey`, `difficulty`); topic names from `code_ground_topics`. A submission to a problem no longer in the bank is counted in the totals and shows under no topic |
| Top coders | Students ranked by problems solved (each problem once), with roll no., branch and batch; at most 50 |
| Guides read / students reading guides | Learning guides read to the end (one per topic) / different students who read at least one |
| Student documents | Documents in the locker, by verification status |

## Campus examinations (V56 to V63)
The examination portal's own tables. Same rules as above: a number counted over students takes the **batch** of the year asked for, a number tied only to a
date takes the **calendar year**, a number kept for the whole college (staff, labs, subjects, programmes) cannot be limited to a year. A deleted student is
counted nowhere.

| Term | Rule |
|---|---|
| Exam cycle | A round of exams (sessional, mid or end semester...) in `campus_exam_cycles`, dated by when it was created. "Exam cycles" |
| Exam paper | One exam of a subject inside a cycle (`campus_exam_papers`), dated by its start time; status AWAITING_PAPER, SUBMITTED (teacher uploaded the test) or APPROVED. A paper belongs to the department of its subject; a subject shared by all departments has none (shown as "Unknown" by branch) |
| Paper approval rate | APPROVED papers ÷ all papers |
| Marks locked rate | Papers already held (end time passed) whose marks the head or coordinator locked ÷ papers held. A paper still to come is not "held" |
| Seat lists sent rate | Papers that have seats allotted and whose seat list was sent ÷ papers that have seats |
| Reminders sent | The day-before and the soon-before reminder of each paper, each counted once |
| Exam registrations | One row per student the paper was published to (`campus_exam_paper_students`), counted per student and paper; "students with exams" counts each student once |
| Exam appearance rate | Students who submitted an attempt of the paper's test ÷ students it was published to, over papers that were held **and** have their test |
| Exam score | The student's **best submitted attempt** in the paper's test, score ÷ max score × 100 (as in the result sheet); the average is over students and papers. **No pass mark exists in the data, so there is no pass rate** and none is invented |
| Roll call / attendance rate | Marks the invigilators entered (PRESENT / ABSENT); attendance rate = PRESENT ÷ students marked |
| Seats allotted | One per student and paper in `campus_exam_seats`, by lab; "lab seats" is the labs' capacity, "exam labs" the number of labs |
| Duties | Duty shifts (`campus_exam_duties`) dated by their start, by lab and staff role; "staff on duty" counts each person once |
| Exam notices / read rate | Notices of the examination department by who they went to (ALL, CYCLE, PAPER, RULES); read rate = recipients with an open time ÷ recipients, students not deleted |
| Staff messages / read rate | Messages between examination staff by kind (MESSAGE, HELP, CHECK, ALERT); read rate = recipients who opened ÷ all recipients |
| Examination staff | Accounts with status ACTIVE (a revoked account is not staff), by role (head, coordinator, dean, HOD, teacher) |
| Subjects | Active subjects, core or elective, by department ("Common" = shared) and semester |
| Sections / class teacher coverage | Sections of a department and batch; coverage = sections with a class teacher ÷ sections |
| Students in sections | Students the examination office put in a section (`campus_exam_student_profile`), by section and semester |
| Elective registrations / list changes | Students registered per elective subject; the registration log counts additions and removals |
| Programmes | The degrees the college listed (`college_programmes`) with their length in years ("course length" = the longest, or each one by programme) |
| Students by programme | Students on the roll by their degree text matched to a listed programme ignoring case, spaces and dots ("B.Tech" = "btech"); a degree not listed is "Not in the list" |

Not answered from the data: a year of study (1st year, final year) needs the degree text and the academic-year month worked out in code, not in a query, so it is not a
split; the examination portal itself shows it.

## The wider set (outcomes, eligibility, interviews, companies, tests, AI practice, NOC, team)
Same year rules: a number over students takes the **batch**, a dated number the **calendar year**, a number kept for the whole college cannot be limited to a year.

| Term | Rule |
|---|---|
| Offer joining rate / days | JOINED ÷ (ACCEPTED + JOINED) offers; days = average of joining date minus offer date over offers that have both |
| Offers with a letter | Live offers (offered, accepted, joined) whose offer letter file is saved ÷ live offers |
| LinkedIn / GitHub | Students with either link filled ÷ students on the roll |
| Stipend / bond | Average monthly stipend (INR) of drives that pay one; drives with a bond (at least 1 month) and the average bond length |
| Eligible seats | One row per student and drive. A student is eligible when included by hand, or, with no override, when the drive's CGPA, 10th, 12th, active-backlog, gap-year, branch and batch rules pass; students debarred, opted out or deleted and drives that are draft, cancelled or deleted are left out. **The placement policy (offer limits, tier upgrade) and required skills are not applied.** A student eligible for 3 drives counts 3 times (split by DRIVE for one drive) |
| Drive apply rate / not applied | Eligible rows where an application exists that is not withdrawn ÷ eligible rows; "not applied" is the rest |
| Eligibility overrides | Hand-made INCLUDE / EXCLUDE entries (split by ACTION) |
| Application withdrawal rate | WITHDRAWN applications ÷ all applications; days before the deadline = application time to the drive's registration deadline, over non-withdrawn applications with a deadline |
| Interview reschedule / no-show / reminder rate | Slots rescheduled at least once ÷ all slots; NO_SHOW ÷ (COMPLETED + NO_SHOW); slots with a reminder sent ÷ (SCHEDULED + COMPLETED). MODE = Online (meeting link), In person (room), Not set |
| Interview ratings | Average of the interviewers' technical / communication / attitude score (1-5) on scorecards, scorecards that left the score empty are not counted |
| Companies | Added in the period (by created date); MoU expiring = MoU end within the next 90 days; follow-up overdue = next follow-up date before today; contact coverage = companies with at least one saved contact; repeat recruiters = hired (live offers) in 2 or more different batches; rating = average 1-5 of feedback entries |
| Documents | Days to verify = upload to verification (verified or rejected ones); waiting over a week = PENDING for more than 7 days |
| Tests | Auto-submitted attempts by REASON (time up, tab switch...); attempts with extra minutes; reviews pending (`review_status = PENDING`); tests created / results released (published tests with results released ÷ published tests); participation = students with a submitted attempt ÷ students |
| Code practice days | Distinct student-days (India time) with at least one Code ground submission |
| AI interviews | Completion = COMPLETED ÷ started; readiness = finished interviews' verdict (Ready / Almost ready / Needs practice); voice answer rate = VOICE ÷ answers; speaking pace = average words per minute of voice answers; purchases by status and the rupees of PAID ones |
| NOC | Requests by status; approval rate = APPROVED ÷ (APPROVED + REJECTED); days = request to decision |
| Team and activity | Team members by role and status; inactive = active members with no login for 30 days; invites by Joined / Revoked / Expired / Waiting; audit events by type, action, user, month; imports and their error rate (preview runs are not counted); scheduled reports; storage in MB; support tickets and hours to first reply |
| Students at risk | Eligible students with no placed offer, no application of any kind and no submitted test attempt |
| Engagement split | Tests and Code ground / Tests only / Code ground only / Neither, from submitted test attempts and Code ground submissions |
| Exam extras | Proctoring setup of papers (camera, voice, tab switch, screen, full screen); hours from the teacher's upload to approval; invigilation hours (duty length); lab utilisation = seats allotted ÷ lab capacity per exam and lab, averaged; notices with an attachment ÷ notices; hours from a staff message to the recipient opening it; exam score bands (Below 40%, 40-60%, 60-80%, 80% and above) |

Not turned into numbers: offer upgrades (a policy matter), the CTC breakup and skills (free text), Code ground drafts, off-campus interest fields, the year of study,
CXO chat content, and the portal's own CXO usage (it would change while it is being counted).

## Not recorded in ProveYu
Higher studies, entrepreneurship, and any placement outside the platform (the NIRF page shows "Not recorded" for these: fill them from your own records).
Also not recorded, so a question about them gets a reply saying so: students' home city or state, the kind of company (product, service,
MNC, startup), class attendance, fees and scholarships, hostel and faculty data, alumni, salary hikes after joining, caste or religion. (The roll call of an
**exam** is recorded, and so are the examination staff: those are answered, see above.)

## How we check
`CxoIsolationIT` seeds known data in every table the metrics read (the campus examination tables included: every exam answer is counted by hand) and checks the exact answer; adds other colleges around it (a big one with the same branch
codes, one with odd data, one empty) and requires every number and every student list of the first college to stay identical; `e2e_cxo_final.py` compares the
15 questions and every student list with plain SQL on a two-college database.
