# Code ground

Code ground is the students' coding practice area (`/student/code-ground`): a study plan of topics, each with a learning guide and
practice problems that are checked on the server, a leaderboard, and a free compiler. The platform admin manages topics, problems and
the problem of the day from **Admin → Code ground**; each college's placement cell sees its students' ranking under **College → Code ground**.

## What a student gets

| Area | What it does |
|---|---|
| Study plan | 10 topics (Basics, Arrays, Strings, Hashing, Stack and Queue, Recursion, Searching and Sorting, Dynamic Programming, Maths and Bits, Lists, Trees and Graphs), 74 problems from easy to hard, a learning guide per topic |
| Learning guide | 8 short lessons per topic: why it matters, real-world use, core idea, syntax, patterns, complexity, common mistakes, going further. Code examples in JavaScript, Python, Java and C++ |
| Problem workspace | Statement, one example, language picker (JavaScript, Python, Java, C++), editor, hint, Reset code, **Run** (one input: the example or the student's own, nothing is scored) and **Submit** (all visible tests, then hidden tests) |
| Help while coding | What the code prints is shown separately from the answer; compile and runtime errors; the input / print code under `solve()` is folded and locked; code is saved on the server (any computer) |
| Rules in the editor | Copy, cut, paste and drag-and-drop are switched off; every submission is saved with its code and time (a notice says so) |
| Problem of the day | Same problem for every student; passing it that day gives its points again (Easy 10, Medium 20, Hard 40), once a day |
| Activity | One-year calendar, current and longest streak (a day counts when a new problem or the problem of the day is solved) |
| My submissions | Every submission with filters (day, result, language, difficulty, name, "not solved yet") and a summary; the last 20 per problem are kept |
| Leaderboard | This week (from Monday 00:00 India time) or all time; whole college, own branch or own batch; top 3, top 10 and the student's own rank. Points: Easy 10, Medium 20, Hard 40, guide 5, plus problem-of-the-day bonuses, each counted once. Equal points: whoever got there first is ahead |
| Free compiler | A plain compiler tab (nothing scored) |

A problem is solved only when the **server** has run the code on every visible and hidden test and all matched; the browser cannot
mark anything solved. Hidden tests show only pass or fail (never their input, answer or error).

## Where the content lives

* **Topics, guides and problems live in the database** (`code_ground_topics`, `code_ground_problems`, `code_ground_tests`). The
  backend ships no problems; a new server gets them by importing the SQL exported from the problem bank.
* The **problem bank** is `scripts/codeground-bank/` (see its README): per problem `problem.json`, `gen.py` (at least 50 tests),
  reference solutions in Python and C++, optional `brute.py` / `naive.cpp`; per topic `guide.json` (beginner to advanced, with SVG
  pictures) and `roadmap.json`. `build.py` checks every problem on a local judge in all four languages, `check_guide.py` every guide,
  `export_sql.py` writes `sql/` for the server.
* Bank problems run all their tests in one process per run (the starter calls `solve()` once per case), with a time limit per
  language: C++ 1x, Java 2x, JavaScript 3x, Python 5x of the problem's limit (`CodeGroundJudge`).
* Starters for problems added by an admin in the portal are made by `CodeGroundStarters.java` (one test per run, as before).
* Judge versions the starters must run on: Node 12, Python 3.8, Java 13, GCC 9 (C++14).

## Admin portal (platform ADMIN)

* **Study plan and questions:** add a topic (with an optional learning guide as JSON), add a question with a form, or upload a JSON file
  (the portal has a sample download; the same sample is `Backend/src/main/resources/codeground-sample/sample.json`).
  Built-in problems can be hidden or shown, not edited.
* A saved question is a **draft**. **Publish** runs the admin's reference solution on the judge against every visible and hidden test
  and also builds and runs the starters of the other three languages; it refuses on any mismatch and says which test failed. Students
  see only published versions. A published problem that students have worked on cannot be deleted, only unpublished (points stay).
* **Problem of the day:** choose a published problem for any coming day. A day left on automatic gets one picked the first time anyone asks,
  and keeps it (adding problems never changes today's problem). Changing today's problem after some students earned the bonus is allowed;
  they keep it.
* Every change is written to the admin audit log.

## Data (migrations V45 to V49)

| Table | Holds |
|---|---|
| `code_ground_progress` | Per student: problems solved or tried, guides read |
| `code_ground_drafts` | The code a student is writing, per problem and language |
| `code_ground_submissions` | Every Submit: code, result, tests passed (last 20 per problem and student) |
| `code_ground_daily` | Problem-of-the-day bonuses given |
| `code_ground_topics`, `code_ground_problems`, `code_ground_hidden` | Admin-added topics and problems (draft and published copies); built-in problems the admin hid |
| `code_ground_schedule` | The problem of each day |

Drafts and submissions hold students' code. Leaderboard points are worked out from these rows (nothing extra is stored), and a problem
that is hidden or unpublished later still counts for points already earned.

## Settings and capacity (Judge0)

Code runs on Judge0 CE (see `README.md`). Settings that matter for a class using Code ground:

| Setting | Default | Suggested for a class | Why |
|---|---|---|---|
| `JUDGE0_MAX_PARALLEL` | 4 | 10 (if the Judge0 VM has the CPUs) | runs the backend sends to Judge0 at once |
| `CODE_QUEUE_WAIT_MS` | 20000 | 90000 | how long a run waits for a free slot before "judge busy" (shared with mock tests) |
| `JUDGE0_POLL_TIMEOUT_MS` | 60000 | 60000 | how long the backend waits for a result |
| `CODE_RUN_RATE_LIMIT_SECONDS` | 5 | 5 | gap between two Runs, or two Submits, of one student |
| `code.ground.leaderboard-cache-seconds` | 20 | 20 | the board is rebuilt at most this often per college, and at once when one of its students earns points |

Measured on one test machine with a 10-CPU Judge0 VM (short program, one student account, bursts of a few minutes, not a long run):

* Judge0 handles about 10 jobs a second for Python and JavaScript and 3.5 for Java and C++. A Submit is 8 jobs (5 visible, 3 hidden); Run is 1.
* Default settings: 20 students pressing Submit together all get their result (p95 31 s); with 40, about 60 % do and the rest see "judge busy".
* `JUDGE0_MAX_PARALLEL=10` with a 90 s wait: 60 of 60 got a correct result (the last after 88 s). 60 Runs together finish in 14 s.
* Pages (overview, problem, leaderboard, submissions) answered 200 users at once with p95 under 0.3 s.

To go further: more Judge0 workers (`COUNT` in `judge0.conf`); `JUDGE0_MAX_PARALLEL` and `CODE_QUEUE_WAIT_MS` set how many runs one
backend sends at once and how long a submission waits for a free slot (with 50 students submitting together, 10 and 60000 gave no
"judge busy" errors).

## Tests

* `Backend`: `CodeGroundIT` (content, run, submit, hidden tests, daily, submissions, leaderboard), `CodeGroundAdminIT` (starters, upload,
  publish, hide, schedule), `SecurityIsolationIT` (three colleges: role walls, data isolation, chat, sign-in).
* `python3 scripts/e2e_code_ground_test.py` against a running backend and the real judge: every bank problem's C++ and Python
  reference ACCEPTED, the naive solutions TIME_LIMIT, the Java / JavaScript starters compile; roles, hidden tests, limits, sandbox.
* `python3 scripts/e2e_code_ground_load_test.py --students 50`: 50 students at once, positive and negative cases, and every account
  checked on its own (submissions, drafts, solved, points, other students and another college).

## Known limits

* Copy-paste is blocked in the browser only; developer tools, extensions or a phone can get around it. There is no plagiarism check
  yet and no typing or tab-switch tracking.
* The free compiler and the mock-test editor keep their own simple behaviour.
* The "sign-in stops after a password change" list and the rate limits are in memory per backend instance.
