# Code ground problem bank

The source of every Code ground topic, learning guide and problem. `build.py` checks each problem on a local judge and writes
`build/`; `export_sql.py` turns `build/` into SQL for the server database (the backend reads topics and problems from MySQL only).

```
python3 scripts/codeground-bank/build.py [topic-or-problem ...] [--quick] [--force] [--jobs N]
python3 scripts/codeground-bank/lib/selftest.py      # the starters print the same answers in all four languages
python3 scripts/codeground-bank/export_sql.py        # build/ -> sql/
```

Needs python3, node, javac (any JDK >= 13) and g++. At most 3 compiles / runs happen at once on the machine (`CG_SLOTS`), also
when several builds run in parallel.

## Layout

```
bank/
  NN-<topic>/                 NN = position on the roadmap
    topic.json                key, title, summary, order, prerequisites
    guide.json                the learning guide (slides), see "Guides" below
    roadmap.json              {"problems": {"<key>": {"order": 1, "pattern": "Two pointers"}}}: order and pattern of each problem
    <problem-key>/
      problem.json            statement, signature, visible tests, given hidden tests, time limit
      gen.py                  generate(rng, h) -> hidden test inputs
      solution.py             reference solve(), Python 3.8          (required)
      solution.cpp            reference solve(), C++ gnu++14         (required)
      brute.py                obviously-correct slow solve()         (recommended for MEDIUM / HARD)
      naive.cpp               correct but too slow solve()           (recommended where a naive approach exists)
      solution.java / .js     optional, checked like the others
```

## How a problem is judged (as on LeetCode)

A student's program is compiled once and runs **all test cases in one process**: the starter reads `T`, then calls `solve()` once
per case and prints a marker plus the answer after each one. Light tests share a run; a test over 64 KB runs alone. Each run has
a CPU time limit:

| language   | limit per run                    |
|------------|----------------------------------|
| C++        | `timeLimitMs`                    |
| Java       | `timeLimitMs` x 2 + 0.5 s        |
| JavaScript | `timeLimitMs` x 3 + 0.3 s        |
| Python     | `timeLimitMs` x 5 + 0.1 s        |

capped at 10 s. When a run is stopped, the case that was running is *Time limit exceeded* and later ones are not run. The answer
is compared after removing trailing spaces and trailing blank lines.

Judge versions: **Python 3.8, Node.js 12, Java 13, GCC 9 (gnu++14)**. Do not use newer features (Python: `math.lcm`,
`functools.cache`, `str.removeprefix`, `int.bit_count`, `list[int]` annotations, `match`; use `lru_cache(None)`, `typing.List`).

## problem.json

```json
{
  "key": "two-sum", "order": 3, "title": "Two sum", "difficulty": "EASY",
  "statement": "Return the indexes ... \n\nConstraints: 2 <= n <= 10^5, -10^9 <= nums[i] <= 10^9",
  "inputFormat": ["nums: the numbers on one line, separated by spaces", "target: an integer"],
  "hint": "...", "note": null, "pattern": "Hash map lookup",
  "args": [{"name": "nums", "type": "int[]"}, {"name": "target", "type": "int"}],
  "returnType": "int[]",
  "cycle": false,           // true: the ListNode parameter is followed by a "pos" line (the tail links to index pos, -1 none)
  "answerOrder": null,      // "any": list items / matrix rows may come in any order; "deep": also the items inside each row
  "timeLimitMs": 1000,      // C++ limit per run, 200..2000
  "tests": [{"input": "2 7 11 15\n9", "output": "0 1"}],         // visible: 2..10, shown to the student
  "hiddenTests": [{"input": "...", "output": "..."}]              // given hidden tests (re-checked)
}
```

Parameter types: `int`, `int[]`, `int[][]`, `string`, `string[]`, `ListNode`, `TreeNode`.
Return types: all the parameter types, plus `long`, `double`, `bool` and `string[][]`.

Input format, one value per parameter in order:

| type       | lines | example                    |
|------------|-------|----------------------------|
| int        | 1     | `42`                       |
| int[]      | 1     | `3 -1 4` (empty: empty line) |
| int[][]    | 1 + k | `2` then `1 2` then `3 4 5` |
| string     | 1     | the whole line, spaces kept |
| string[]   | 1     | `apple bat cat` (no spaces inside an item) |
| ListNode   | 1 (+1 with cycle) | `1 2 3` (+ `pos`) |
| TreeNode   | 1     | level order with null: `1 2 3 null 4` (empty tree: empty line) |

Output: `int`/`long` as digits, `bool` as `true`/`false`, `double` with 5 decimals, lists space-separated, matrices one row
per line, `ListNode` as its values, `TreeNode` in level order with `null` (trailing nulls removed).

**Answers must be unique.** If several answers would be right, change the statement so one is required (e.g. "return the
pairs in increasing order", "the smallest index", "the lexicographically smallest order"), or set `answerOrder` when only the
order of a list is free.

## gen.py

```python
def generate(rng, h):
    tests = [h.case([1, 2, 3], 4), h.case([], 0)]                       # hand-picked edge cases
    for _ in range(20):
        n = rng.randint(1, 8)
        tests.append(h.case(h.ints(rng, n, -10, 10), rng.randint(-20, 20)))  # small random (brute force checks these)
    tests.append(h.stress(h.case(h.ints(rng, 10**5, -10**4, 10**4), 7)))  # the largest sizes
    return tests
```

`rng` is seeded from the problem key (same tests every build). `h` is `lib/gen.py`: `case`, `stress`, `tree`, `lst`, `cyc`,
`rows`, `ints`, `distinct`, `sorted_ints`, `perm`, `word`, `matrix`, `grid`, `random_tree`, `bst`, `balanced_bst`, `edges`,
`tree_edges`, `connected_edges`, `dag_edges`, `weighted`, `INT_MIN`, `INT_MAX`. Use `h.rows(m)` for an `int[][]` that may be empty.

What a good set of tests has (at least 50 distinct tests including the visible and given ones, at most 120; only when every
input the constraints allow is already a test, e.g. a single `n <= 10`, set `"exhaustiveTests": true` and fewer are accepted):

1. **Edge cases by hand**: smallest sizes, empty input where allowed, one element, all equal, all negative, sorted and reverse
   sorted, duplicates, the answer at the first / last position, no answer, the extreme values of the constraints (overflow).
2. **Small random** tests (sizes up to ~10): many of them; `brute.py` checks these.
3. **Medium random** tests.
4. **Stress** tests with `h.stress(...)`: 2-4 at the largest sizes, shaped to be the worst case for a naive or careless solution
   (sorted input for a naive quicksort, all-equal values, a path-shaped tree, a long chain in a graph).

Every test must satisfy the statement's constraints. Data budget: one input at most 600 KB, all tests of a problem at most 2.5 MB.
If the constraints promise more than that, lower them in the statement (e.g. `n <= 10^5` with `|value| <= 10^4`).
`long` answers must stay below 2^53 (JavaScript numbers). Keep lists and path-shaped trees at most 5000 deep (recursive
solutions in JavaScript and Python must not overflow the stack).

## Time limits

Pick `timeLimitMs` so that the reference solutions use at most half of the limit in every run (build enforces it) and an
asymptotically worse solution fails: with n = 10^5 an O(n^2) C++ solution takes ~10 s, so 1000 ms rejects it. `naive.cpp`
proves it: the build requires it to time out on at least one stress test.

## Guides

`guide.json` is a list of slides, beginner to advanced:

```json
{
  "level": "Beginner",                  // Beginner | Intermediate | Advanced
  "tag": "Pattern",                     // Why it matters | Real-world use | Core idea | Syntax | Pattern | Template | Complexity | Pitfalls | Interview tips | Practice
  "title": "Two pointers from both ends",
  "points": ["...", "..."],
  "code": {"python": "...", "javascript": "...", "java": "...", "cpp": "..."},   // or null
  "visual": {"svg": "<svg ...>", "caption": "..."},                               // or null
  "pattern": "Two pointers",            // or null: the pattern this slide teaches (matches roadmap.json)
  "problems": ["pair-sum-sorted", "container-with-most-water"]                  // practice problems for this slide, in order
}
```

SVG rules: one self-contained `<svg>` with a `viewBox` (width up to 720), drawn for a white card; no `<script>`, no event
attributes, no `<foreignObject>`, no external links or images, no web fonts (use `font-family="sans-serif"` / `monospace`);
at most 12 KB.

## Putting the bank on the server

1. Deploy the backend first. Flyway runs `V51__code_ground_bank.sql` on start (table `code_ground_tests`, columns
   `code_ground_topics.position` / `prerequisites`). The backend no longer ships built-in problems: topics and problems come
   from the database only.
2. Build and export (on any machine with the toolchain):

   ```
   python3 scripts/codeground-bank/build.py          # every problem, all four languages
   python3 scripts/codeground-bank/check_guide.py    # every guide
   python3 scripts/codeground-bank/export_sql.py     # -> scripts/codeground-bank/sql/
   ```

3. Import with the script (it checks the connection and the tables, runs the files in order, and prints the counts):

   ```
   tar czf codeground-data.tgz import_sql.sh sql        # on your machine, in scripts/codeground-bank; copy it to the server
   tar xzf codeground-data.tgz && bash import_sql.sh   # on the server; or: bash import_sql.sh --env-file /path/to/backend.env
   ```

   Or by hand, in file order (each file is one transaction of upserts, so it can be run again):

   ```
   for f in scripts/codeground-bank/sql/*.sql; do
     mysql --default-character-set=utf8mb4 --max-allowed-packet=64M -h HOST -u USER -p PROVEYU < "$f"
   done
   ```

   `00-schema.sql` is the same as V51 and is harmless when the backend already applied it. `99-check.sql` prints the
   problems and tests per topic.
4. The backend picks the content up within 15 seconds (content cache); no restart is needed.

To change a problem later: edit it under `bank/`, build it, export, and import that topic's file again. Students' progress,
drafts and submissions are kept (they refer to problem keys). Problems removed from the bank are unpublished, not deleted.

Judge settings that matter: C++ is compiled with `-O2` (`codeground.judge.cpp-compiler-options`; set it empty if your Judge0
refuses `compiler_options`), the CPU cap is `code.execution.judge0.max-cpu-time-limit-seconds` (10 s: Python's limit on a
2000 ms problem), and one run may print up to 1 MB.
