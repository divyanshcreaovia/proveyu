"""
A local stand-in for the Judge0 judge: compiles a program once and runs it on batches of tests with a CPU time limit, the way the
backend sends them (see chunks()). Versions differ a little from the judge's (Python 3.8, Node 12, Java 13, GCC 9), so the build
keeps every reference solution well inside its limit.
"""
import contextlib
import fcntl
import math
import os
import resource
import shutil
import subprocess
import tempfile
import threading

from . import harness

# Time limit per language = the problem's base limit (C++) x multiplier + start-up allowance. Same numbers as the backend
# (CodeGroundLimits.java). Multipliers follow common judges: HackerEarth / CodeChef give Java 2x, Python 3-5x.
MULTIPLIER = {"cpp": 1.0, "java": 2.0, "javascript": 3.0, "python": 5.0}
STARTUP_MS = {"cpp": 0, "java": 500, "javascript": 300, "python": 100}
MAX_CPU_S = 10.0  # the backend's hard cap (code.execution.judge0.max-cpu-time-limit-seconds)

# A test whose input + expected output is larger than HEAVY runs alone; lighter ones share a run of at most CHUNK bytes / cases.
HEAVY = 64 * 1024
CHUNK = 256 * 1024
CHUNK_CASES = 64


# At most SLOTS compiles / runs at once on this machine, also across several builds running at the same time (CG_SLOTS to change).
SLOTS = int(os.environ.get("CG_SLOTS", "3"))
LOCK_DIR = os.path.join(tempfile.gettempdir(), "codeground-slots")


@contextlib.contextmanager
def slot():
    os.makedirs(LOCK_DIR, exist_ok=True)
    files = [open(os.path.join(LOCK_DIR, "slot%d" % i), "a") for i in range(SLOTS)]
    held = None
    try:
        while held is None:
            for f in files:
                try:
                    fcntl.flock(f, fcntl.LOCK_EX | fcntl.LOCK_NB)
                    held = f
                    break
                except BlockingIOError:
                    continue
            if held is None:
                fcntl.flock(files[os.getpid() % SLOTS], fcntl.LOCK_EX)  # wait on one slot
                held = files[os.getpid() % SLOTS]
        yield
    finally:
        if held is not None:
            fcntl.flock(held, fcntl.LOCK_UN)
        for f in files:
            f.close()


def limit_ms(base_ms, language):
    return min(MAX_CPU_S * 1000, base_ms * MULTIPLIER[language] + STARTUP_MS[language])


def chunks(tests):
    """Indexes of tests, grouped into runs: heavy tests alone, light ones together (in order)."""
    out, cur, size = [], [], 0
    for i, t in enumerate(tests):
        weight = len(t["input"]) + len(t.get("output") or "")
        if weight > HEAVY:
            if cur:
                out.append(cur)
                cur, size = [], 0
            out.append([i])
            continue
        if cur and (size + weight > CHUNK or len(cur) >= CHUNK_CASES):
            out.append(cur)
            cur, size = [], 0
        cur.append(i)
        size += weight
    if cur:
        out.append(cur)
    return out


class Program:
    def __init__(self, language, code, workdir=None):
        self.language = language
        self.dir = tempfile.mkdtemp(prefix="cg-%s-" % language, dir=workdir)
        self.error = None
        self.cmd = None
        if language == "python":
            self._write("main.py", code)
            self.cmd = ["python3", "main.py"]
        elif language == "javascript":
            self._write("main.js", code)
            self.cmd = ["node", "main.js"]
        elif language == "java":
            self._write("Main.java", code)
            with slot():
                r = subprocess.run(["javac", "--release", "13", "-nowarn", "-Xlint:-options", "-encoding", "UTF-8", "Main.java"],
                                   cwd=self.dir, capture_output=True, text=True, timeout=120)
            if r.returncode:
                self.error = r.stderr or r.stdout
            self.cmd = ["java", "-cp", ".", "Main"]  # as Judge0 runs it: no flags
        elif language == "cpp":
            self._write("main.cpp", code)
            with slot():
                r = subprocess.run(["g++", "-std=gnu++14", "-O2", "-w", "-o", "main", "main.cpp"], cwd=self.dir, capture_output=True,
                                   text=True, timeout=120)
            if r.returncode:
                self.error = r.stderr or r.stdout
            self.cmd = ["./main"]
        else:
            raise ValueError(language)

    def _write(self, name, code):
        with open(os.path.join(self.dir, name), "w", encoding="utf-8") as f:
            f.write(code)

    def run(self, stdin, cpu_ms, wall_ms=None):
        """dict(stdout, stderr, exit, timed_out, cpu_ms)."""
        with slot():
            return self._run(stdin, cpu_ms, wall_ms)

    def _run(self, stdin, cpu_ms, wall_ms=None):
        cpu_s = cpu_ms / 1000.0
        wall_s = (wall_ms or cpu_ms * 2 + 2000) / 1000.0

        def limits():
            hard = int(math.ceil(cpu_s)) + 1
            resource.setrlimit(resource.RLIMIT_CPU, (hard, hard + 1))
            resource.setrlimit(resource.RLIMIT_STACK, (resource.RLIM_INFINITY, resource.RLIM_INFINITY))

        p = subprocess.Popen(self.cmd, cwd=self.dir, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                             preexec_fn=limits)
        out, err = [], []
        readers = [threading.Thread(target=lambda: out.append(p.stdout.read())),
                   threading.Thread(target=lambda: err.append(p.stderr.read()))]
        for r in readers:
            r.start()
        killed = []
        timer = threading.Timer(wall_s, lambda: (killed.append(1), p.kill()))
        timer.start()
        try:
            p.stdin.write(stdin.encode("utf-8"))
            p.stdin.close()
        except BrokenPipeError:
            pass
        _, status, ru = os.wait4(p.pid, 0)
        timer.cancel()
        p.returncode = os.waitstatus_to_exitcode(status) if hasattr(os, "waitstatus_to_exitcode") else status
        for r in readers:
            r.join()
        used = (ru.ru_utime + ru.ru_stime) * 1000
        timed_out = bool(killed) or used > cpu_ms
        return dict(stdout=(out[0] if out else b"").decode("utf-8", "replace"), stderr=(err[0] if err else b"").decode("utf-8", "replace"),
                    exit=p.returncode, timed_out=timed_out, cpu_ms=used)

    def close(self):
        shutil.rmtree(self.dir, ignore_errors=True)


def judge(program, tests, base_ms, stop_at_first=False):
    """Runs every test in chunks. Per test: dict(status, answer, printed, ms, error); status OK / TLE / RE / NOT_RUN.
    Also returns the CPU time of each chunk as a fraction of the limit."""
    res = [None] * len(tests)
    usage = []
    lim = limit_ms(base_ms, program.language)
    for group in chunks(tests):
        r = program.run(harness.batch_input([tests[i]["input"] for i in group]), lim)
        usage.append((group, r["cpu_ms"] / lim))
        parsed = harness.parse_output(r["stdout"], len(group))
        over = None  # a run over its CPU limit that finished before it was killed: Judge0 would have stopped it at the limit
        if r["timed_out"] and all(p["finished"] for p in parsed):
            done = [p["ms"] or 0.0 for p in parsed]
            spent = max(0.0, r["cpu_ms"] - sum(done))  # start-up and reading time, before the first case
            over = len(group) - 1
            for k, ms in enumerate(done):
                spent += ms
                if spent > lim:
                    over = k
                    break
        for k, i in enumerate(group):
            p = parsed[k]
            if over is not None and k >= over:
                res[i] = dict(status="TLE" if k == over else "NOT_RUN", answer="", printed=p["printed"], ms=None,
                              error="Time limit exceeded" if k == over else None)
            elif p["finished"]:
                res[i] = dict(status="OK", answer=p["answer"], printed=p["printed"], ms=p["ms"], error=None)
            elif p["started"]:
                res[i] = dict(status="TLE" if r["timed_out"] else "RE", answer="", printed=p["printed"], ms=None,
                              error=r["stderr"][-2000:])
            else:
                res[i] = dict(status="NOT_RUN" if (r["timed_out"] or r["exit"]) else "RE", answer="", printed="", ms=None,
                              error=r["stderr"][-2000:])
        if stop_at_first and any(res[i]["status"] != "OK" for i in group):
            break
    for i in range(len(res)):
        if res[i] is None:
            res[i] = dict(status="NOT_RUN", answer="", printed="", ms=None, error=None)
    return res, usage
