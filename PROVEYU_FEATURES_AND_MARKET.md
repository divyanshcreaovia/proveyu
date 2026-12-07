# ProveYu: features, market se tulna, aur No. 1 banne ka plan

_Tareekh: 4 Dec 2026 (pichla version: 26 Nov 2026). Internal document._

**Pichle version se kya naya hai:** **Campus Examination portal** (paanchva workspace), exam proctoring ke naye controls (camera, voice, tab, full screen, Esc), exam staff ke liye proctoring log aur screenshots, college portal ke naye kaam (to-do, bulk actions, reports), CXO portal ke upgrade, Code ground ka 374-problem bank, admin me pricing, live notifications, aur public website ka naya content (ecosystem, For leadership, For examination, phone design).

**Kaise banaya:** features code ke routes, menu aur API list se liye gaye hain. Iska matlab feature **maujood** hai, yeh nahi ki har ek ki quality jaanchi gayi hai. Jo automated tests se jaanche gaye hain unka zikr jahan hai wahan likha hai. Competitors ki jaankari 26 Nov ke web search se hai, zyadatar unke **apne marketing pages** se. Maine unke products chala kar nahi dekhe, aur is round me market research dobara nahi kiya.

---

## 1. Seedha jawab

- ProveYu me placement chalane, preparation karane, **college exams chalane** aur leadership ko report dene ke features **ek hi platform** me hain, paanch alag workspaces ke saath ek hi live data par. Yahi sabse badi taakat hai.
- Alag-alag features me se zyadatar kisi na kisi competitor ke paas hain. "Sirf hamare paas hai" kisi ek feature ke liye saabit nahi hota. Jo cheez shayad alag hai: **placement + college exam + leadership dashboard ek jagah** (aise vendors maine nahi dekhe, par demo leke confirm karo).
- No. 1 banne ke liye naye features se zyada zaroori hain: **bharosemand chalna, placement ke natije badhana, aur college ka kaam aasan karna**.

---

## 2. Portals ek nazar me

| Portal | Kaun use karta hai | Login |
|---|---|---|
| Public website | Koi bhi | `/` |
| College (Placement cell) | TPO, coordinator, viewer | `/college/login` |
| Student | College ke student | `/student/login` |
| Company Drive Room | Recruiter (invite se) | `/company/login` |
| Campus Examination **(naya)** | Exam head, coordinator, dean, HOD, teacher | `/exam/login` |
| Leadership (CXO) | Director, principal, leadership | `/cxo/login` |
| Platform admin | ProveYu team | `/admin/login` |

---

## 3. Features, portal ke hisaab se

### 3.1 Public website
- Home (campus ecosystem ka summary, paanch workspaces, before/after, code arena, FAQ), For colleges, For students, **For leadership, For examination**, How it works, Pricing
- Pricing enquiry form (quote ke liye, fixed plan nahi)
- Portal chunne (`/select-role`) aur login ke pages, ek hi design me
- Phone ke liye alag layout (slim header aur announcement, swipe karne wale workspace cards)
- Google ke liye naya title/description, `robots.txt` aur `sitemap.xml`

### 3.2 College portal (TPO, coordinator, viewer)
| Area | Features |
|---|---|
| Account | Registration, e-mail verify, admin approval, team invite, 3 roles, coordinator ko branch tak seemit karna |
| Dashboard | KPIs, charts, drive funnel, global search, **to-do list (naya)** |
| Students | Add, bulk import (Excel/CSV) with history, export, status, soft delete aur restore, documents verify karna |
| Companies | Records, contacts, feedback, recruiter invite, export |
| Drives | Create, clone, status flow, eligibility rules, override, applicants, **bulk status aur bulk actions (naye)**, export |
| Rounds | Multiple rounds, results type ya upload, auto aage badhna, scorecards |
| Interviews | Schedule, bulk schedule, clash check, reschedule, reminder |
| Offers | Create, letter (PDF), status, export |
| Tests | Apne mock test aur exams upload (naya upload dialog), schedule window, live monitor, proctoring log aur screenshots, extra time, marks, CSV register, **per-test proctoring controls (3.7)** |
| Code ground | Student leaderboard (branch, batch filter) |
| Off-campus | Jobs, NOC approve/reject (college letterhead par PDF), export |
| Communication | Announcements (audience chunkar), chat (files ke saath) |
| Reports | 7 reports (NIRF/NAAC-style placement summary, branch, company, CTC, drive, alumni, skill-gap); xlsx/CSV/PDF; scheduled e-mail |
| Settings | Profile, logo, branches, batches, CTC tiers, placement policy, e-mail templates |
| Audit | Har badlav ka log |

### 3.3 Student portal
| Area | Features |
|---|---|
| Account | Roll number + e-mail se signup, password reset |
| Dashboard | Overview aur readiness checklist |
| Placement | Drives dekhna aur apply, applications aur rounds, withdraw, interviews, offers accept/decline, offer letter |
| Off-campus | Field ke hisaab se jobs, save, status, NOC request |
| Mock tests | Timed tests (MCQ aur coding), result, history, camera/mic/tab proctoring |
| College exams | College ke exams (**Examination portal se publish hue**) aur practice tests; exam ki window ka shuru aur end din dono screen par |
| Code ground | Neeche alag section |
| AI interview | Voice ya typed jawab, follow-up sawaal, report; free quota (har 15 din me ek), extra ke liye UPI |
| Baaki | Announcements, placement cell se chat, document locker, profile, **live notifications**, help & support, dark mode |

**Code ground** (committed, 29 Nov):
- Study plan: 10 topics, **374-problem bank**, learning guides (4 languages)
- JavaScript, Python, Java, C++; Run (apna input), Submit, **multi-test judge**, hidden tests, hints, print debugging
- Locked input code, copy-paste band, code server par save
- Problem of the day (double points), streak graph, submissions history aur filters
- Leaderboard (weekly, all time; college, branch, batch)
- Free compiler
- Load test hua tha (commit message ke hisaab se)

### 3.4 Company Drive Room (recruiter)
Invite se login, apne drives (dusre drives nahi dikhte), applicants (filters, resume, ZIP), rounds chalana, results aur scorecards, offers aur letters, drive report.

### 3.5 Leadership (CXO) portal
AI Studio (sawaal likh kar dashboard banana), dashboards save, edit, pin, aur AI summary. AI sirf ek tay catalog se metrics **chunta** hai; SQL code me likha hai, model nahi likhta. Sawaal me saal ("2025", "2024 vs 2026"), tareekh ("1 Jan se 31 Oct 2026", "march 2026") aur Hinglish ("...se pehle", "...ke baad") samajhta hai. Metrics: placement, offers aur CTC, drives aur funnel, rounds, interviews, recruiters, mock tests, AI interviews, off-campus, announcements, proctoring, CGPA, offer decisions, **Code ground**. Detail: `docs/CXO_PORTAL.md`.

### 3.6 Campus Examination portal (naya)
College ke examination department ke liye. Placement portal jaisa hi look, par menu har insaan ke role ke hisaab se badalta hai. Accounts ProveYu (admin) college ke liye banata hai; exam head apni team banata hai.

**Roles:**
| Role | Kya kar sakta hai |
|---|---|
| Examination head | Poora department: staff, setup, schedule, publish, marks lock, results |
| Examination coordinator | Head ka roz ka kaam: setup, schedule, papers approve, publish. Staff nahi sambhal sakta |
| Dean | Saare departments dekh sakta hai (read only), notices, staff list |
| HOD | Apne department ke exams dekhta hai (read only) |
| Teacher | Apne subjects ke papers upload karta hai aur marks bharta hai |

**Kaam ke hisse:**
| Area | Features |
|---|---|
| Exam rounds | Ek round = ek set of exams (jaise "Sessional 1"). Round banana, har subject ka paper jodna, round check (clash), **poora round ek click me students ko publish / unpublish** |
| Papers | Teacher paper upload karta hai; coordinator/head **approve ya reject** karta hai (maker aur checker); paper ka title subject ke code aur naam se banta hai |
| Students aur seating | Paper ke students, seating arrange aur students ko bhejna, seating export |
| Monitor | Live monitor, extra time, attempt review, export |
| Proctoring log | Har attempt ka log (camera, voice, tab, full screen events) aur **screenshots**, sirf us college ke staff ko |
| Marks | Marks entry, **marks lock / unlock**, results release |
| Set up | Students, classes (class teacher), sections, subjects (teachers aur classes se jodna), labs |
| Notices | Students aur staff ko notice, files ke saath, read receipts |
| Staff & roles | Staff add/edit, role badalna, password reset, revoke / restore (kam se kam ek active head rehta hai) |
| Reminders | Exam se pehle reminders |

Students exam apne **student portal** me hi dete hain (alag login nahi).

### 3.7 Proctoring (student exam ke dauran)
Har test ke liye college chunta hai kya on rahega (migration `V55`); purane tests me sab on rehta hai.

| Check | Kaise kaam karta hai |
|---|---|
| Camera | Browser me chalne wala face landmarker (MediaPipe): face nahi, kai chehre, nazar hatna |
| Voice | Voice activity detection (Silero VAD, browser me): bolna pakadta hai; audio record karke server par nahi bheja jaata |
| Tab switch | Tab ya window badalna; tay limit ke baad **auto submit** |
| Full screen | Full screen chhodna ek warning ki tarah gina jaata hai. **Esc ek baar dabane se bahar nahi nikalta (Chrome/Edge, https/localhost), lagbhag 2 second dabaye rakhne par nikalta hai.** Firefox/Safari me Esc pehle jaisa chalta hai aur warning count hoti hai |
| Screenshot | AI warning par ek snapshot (10 second me ek), server par files me |
| Consent | Bina consent ke proctoring nahi (403 `CONSENT_REQUIRED`) |

- AI events (camera, voice) kabhi apne aap submit nahi karte, sirf flag karte hain; **sirf tab-switch limit** par auto submit hota hai.
- Jaanch: backend ke automated tests me `ProctoringIT` aur `ResultsReleaseIT`; headless Chrome me camera/voice fake media se test hua. **Asli camera/mic, Safari, aur asli keyboard Esc-hold abhi test nahi hue.**

### 3.8 Platform admin
Dashboard, colleges approve/suspend, users (block, password reset), admins, CXO accounts, **examination staff accounts**, UPI payments verify, off-campus jobs (manual aur roz ka auto import), mock tests upload/publish, Code ground (sawaal, topics, JSON upload, daily sawaal), proctoring review, support tickets, pricing enquiries aur **pricing**, broadcast, settings, audit log, code-runner health.

### 3.9 Poore platform par
- Live notifications (chat WebSocket par `notification.new` signal, polling nahi)
- Dark mode; public site ka phone layout
- Har college ka data alag; role ke hisaab se access; audit log
- Tests: backend me 32 integration tests (`*IT.java`) aur 30 unit test files, frontend me 79 tests (Vitest); `ng build` aur backend compile pass

---

## 4. Market se tulna

| Category | Udaharan | Woh kya batate hain |
|---|---|---|
| Placement management | InCruiter, Wishire, RB Tech, PrepInsta Optimus | Drives, shortlisting, offer tracking, analytics; Wishire: readiness score aur NAAC/NIRF report; RB Tech: mobile apps |
| Assessment aur proctoring | iamneo (NeoPAT), CodeTantra, HackerRank | Adaptive tests, AI proctoring, screen/camera recording, browser lockdown |
| AI interview aur resume | InterviewEra, AbhyaX, HireEdge, PrepFree | Voice mock interview, **ATS resume builder**, JD match, batch-wise readiness |
| Opportunities aur contests | Unstop, Internshala | Hackathons, quizzes, internships, certificates, mobile app |

| Feature | ProveYu | Market me |
|---|---|---|
| Drive, eligibility, rounds, offers | Hai | Aam (zaroori cheez) |
| Company ka apna Drive Room | Hai | Recruiter portal kuch vendors dete hain |
| Mock tests, coding, proctoring | Hai (per-test controls, screenshots, full screen) | Aam; bade players ka proctoring zyada gehra (screen recording, lockdown browser) |
| **College ke apne exams ka alag portal (maker-checker, seating, marks lock)** | **Hai (naya)** | Exam management aksar alag ERP/exam software hota hai; placement ke saath ek jagah maine nahi dekha |
| Coding practice, leaderboard, streak | Hai (374 problems) | Practice platforms par aam |
| AI mock interview | Hai | Bahut bheed |
| Off-campus jobs + NOC workflow | Hai | NOC wala hissa mujhe kisi source me nahi dikha |
| AI se leadership dashboard | Hai | Mujhe kisi source me nahi dikha |
| NIRF/NAAC-style report | Hai (summary) | Kuch vendors dete hain |
| Resume builder / ATS check | **Nahi** | Kaafi vendors dete hain |
| Monthly readiness score | **Nahi** (planned: `READINESS_ASSESSMENT.md`) | Wishire, iamneo, AbhyaX |
| Mobile app / PWA | **Nahi** (sirf phone-friendly website) | RB Tech, Internshala |
| SMS / WhatsApp alerts | **Nahi** | Verify nahi kiya |
| Screen recording / lockdown browser | **Nahi** (camera snapshots aur tab/full screen checks hain) | Bade assessment tools |
| Code plagiarism check | **Nahi** | Bade assessment tools me aam maana jata hai |
| Hackathons / inter-college contests | **Nahi** | Unstop |
| Alumni mentorship | **Nahi** (sirf alumni report) | Kuch campus ERPs |

"Mujhe nahi dikha" ka matlab yeh nahi ki kisi ke paas nahi hai. Demo lekar confirm karo.

---

## 5. Abhi turant theek karne wali baatein

1. **College portal me ek galat line:** student drawer "resume builder" ka zikr karta hai, jo maujood nahi (`students/student-drawer.ts`). Dobara dekha: line abhi bhi hai.
2. **Purane version naam:** mock test editor "Java 21, Node 20" dikhata hai, jabki 26 Nov ki jaanch me Judge0 par Java 13 aur Node 12 mile the. Judge0 images update karna sochiye.
3. **Judge0:** SSH tunnel ki jagah internal network. 26 Nov ke load test me 40 ek saath Submit par 40% ke aas-paas ko "busy" mila (default settings).
4. **Docs adhoore hain:** `README.md` ki portal table me **Examination portal** nahi hai; migration ginti dobara dekho (ab 60 migration files, `V55` tak).
5. **Naya portal, kam test:** Examination portal par poore flow ka load test (500+ students ek saath) nahi hua, aur asli camera/mic aur Esc-hold alag-alag browsers me test nahi hue.
6. **Google snippet:** proveyu.com ka purana description Google me dikhta hai; naya `index.html` deploy karke Search Console me indexing request karni hai (home aur `/how-it-works` dono).
7. **Purane uploaded exam papers:** jinke title galat ban gaye the, unke liye ek baar SQL chalani hai (fix sirf naye upload par lagta hai).

---

## 6. No. 1 banne ka plan

### Phase 1 (0–3 mahine): bharosa
| Kaam | Kyun |
|---|---|
| Production setup: monitoring, backup, restore drill, error alerts | Placement ya exam ke din system girna matlab college gaya |
| Load test poore flows par (exam 500+ students) | Abhi sirf Code ground ka load test hua hai |
| Security audit, 2FA staff ke liye | Student data, offer letters aur exam marks |
| **DPDP taiyari** | Rules November 2025 me notify hue; mukhya zimmedariyan May 2027 se. Consent, data delete, breach process. **Camera/mic data aur screenshots par khaas dhyan** (ab screenshots store hote hain). Vakil se confirm karo |
| 3–5 pilot colleges (placement aur exam dono), har hafte feedback | Asli zaroorat yahin pata chalegi |

### Phase 2 (3–9 mahine): natije
| Kaam | Kyun |
|---|---|
| **PROVEYU readiness score** (aptitude, coding, communication, interview) | Sabse bada gap. Aapke paas data pehle se hai (tests, code ground, AI interview); ise ek score me jodo, TPO ko trend dikhao, drives me eligibility banao |
| **Resume builder + ATS check** | Har student ko chahiye |
| Aptitude aur verbal practice bank, company-wise sets (TCS, Infosys, Wipro) | Placement tests ka bada hissa |
| Mobile (pehle PWA), push, e-mail ke saath WhatsApp | Student phone par hai |
| Weak students ke liye remedial plan | "Report" se "sudhaar" tak |
| Exam portal: result analytics, hall ticket, revaluation (sujhav, abhi bana nahi) | College ke exam department ka roz ka kaam |

### Phase 3 (9–18 mahine): network
| Kaam | Kyun |
|---|---|
| Company marketplace: ek company kai colleges me drive | Yeh asli moat hai. Jitne college, utni companies, aur ulta |
| Verified skill profile jo company dekh sake | Student platform chhodna nahi chahega |
| Inter-college contests aur hackathons | Muft prachar |
| Alumni mentorship aur referrals | Placement ke mauke badhte hain |
| ERP/SSO integration, public API | Bade institutions ke liye zaroori |
| Plagiarism aur contest mode | Ranking par company tabhi bharosa karegi |

### Naapne ke number
- College: kitne drive platform par chale, TPO ke kitne ghante bache, kitne exams platform par chale
- Student: weekly active %, readiness score me sudhaar, interview-se-offer %
- Business: pilot se paid, renewal %, har college par companies

### Kya mat karo
- 20 naye features ek saath. Phase 1 pura kiye bina aage mat badho.
- LMS ya poora college ERP banana. Placement aur exam me sabse achha banna zyada kaam aayega.
- Public site par woh likhna jo abhi bana nahi.

---

## 7. Sources (vendor claims; independently verify nahi, 26 Nov ke round se)
- [PlacementPilot comparison](https://placementpilot.ai/blog/best-placement-management-software-india)
- [InCruiter campus placement](https://incruiter.com/solutions/campus-placement)
- [Wishire for colleges](https://wishire.in/for-colleges)
- [RB Tech placement software](https://www.rbtechservices.in/placement-management-software)
- [PrepInsta Optimus press coverage](https://indiaeducationdiary.in/prepinsta-transforms-over-100-colleges-with-its-placement-automation-software-optimus-digitising-3-5-lakh-assessments/)
- [iamneo for colleges](https://iamneo.ai/ai-assessment-platform-for-colleges/)
- [CodeTantra review](https://greatify.ai/blog-posts/codetantra-online-exam-platform-review)
- [Coding assessment tools comparison (HackerRank)](https://www.hackerrank.com/writing/best-coding-assessment-tools)
- [InterviewEra](https://interviewera.com/), [AbhyaX](https://edu.abhyax.co.in/), [HireEdge](https://www.hireedge.in/), [PrepFree](https://www.prepfree.in/)
- [Unstop campus hiring](https://unstop.com/blog/top-campus-hiring-platforms)
- [DPDP Rules notification (Bar and Bench)](https://www.barandbench.com/view-point/meity-notifies-final-digital-personal-data-protection-rules-2025), [timeline (India Briefing)](https://www.india-briefing.com/news/dpdp-rules-2025-india-data-protection-law-compliance-40769.html)
