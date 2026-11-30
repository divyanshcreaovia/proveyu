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

## Not recorded in ProveYu
Higher studies, entrepreneurship, and any placement outside the platform (the NIRF page shows "Not recorded" for these: fill them from your own records).
Also not recorded, so a question about them gets a reply saying so: students' home city or state, the kind of company (product, service,
MNC, startup), attendance, fees and scholarships, hostel and faculty data, alumni, salary hikes after joining, caste or religion.

## How we check
`CxoIsolationIT` seeds known data in every table the metrics read and checks the exact answer; adds other colleges around it (a big one with the same branch
codes, one with odd data, one empty) and requires every number and every student list of the first college to stay identical; `e2e_cxo_final.py` compares the
15 questions and every student list with plain SQL on a two-college database.
