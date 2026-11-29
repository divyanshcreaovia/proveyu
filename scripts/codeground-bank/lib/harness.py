"""
Starter programs for Code ground problems, in the four judge languages (python, javascript, java, cpp).

A starter is what the student sees: the node classes (if any), an empty solve(), and below a marked line the code that reads the
input and prints the answer. The reading code runs solve() once per test case, so a whole batch of tests needs one compile and
one process (as LeetCode does), instead of one judge submission per test.

stdin  : first line T, then T test cases one after another. Each case is exactly the lines its parameters read
         (int / string / int[] / string[] / ListNode / TreeNode: one line each; int[][]: a count line, then that many rows;
          ListNode with a cycle: the values line, then the pos line).
stdout : per case i (0-based)
             \\n##PROVEYU-CASE i##\\n
             ...whatever solve() printed while debugging...
             \\n##PROVEYU-ANSWER i <milliseconds>##\\n
             <the answer>\\n
         The output is flushed after every case, so when the judge stops a slow program the finished cases are still there and
         the case that was running is the one that hit the time limit.

Must run on the judge's versions: Python 3.8, Node.js 12, Java 13, GCC 9 (gnu++14). No ?? or ?. in JavaScript.
"""

CASE = "##PROVEYU-CASE"
ANSWER = "##PROVEYU-ANSWER"
LANGUAGES = ("python", "javascript", "java", "cpp")
ARG_TYPES = ("int", "int[]", "int[][]", "string", "string[]", "ListNode", "TreeNode")
RETURN_TYPES = ("int", "long", "double", "bool", "string", "int[]", "string[]", "int[][]", "string[][]", "ListNode", "TreeNode")
ORDERS = (None, "any", "deep")  # any: a list's items / a matrix's rows may come in any order; deep: also the items inside each row

FOOTER_LINE = {
    "python": "# ----- Input is read and the answer is printed for you: no need to change below -----",
    "javascript": "// ----- Input is read and the answer is printed for you: no need to change below -----",
    "java": "    // ----- Input is read and the answer is printed for you: no need to change below -----",
    "cpp": "// ----- Input is read and the answer is printed for you: no need to change below -----",
}
NOTE = "solve() is called once for every test case: do not keep answers in global or static variables between calls."


def lines_read(args, cycle=False):
    """How many input lines one case reads, for fixed-size parameters (None when an int[][] makes it depend on the input)."""
    n = 0
    for a in args:
        if a["type"] == "int[][]":
            return None
        n += 2 if (a["type"] == "ListNode" and cycle) else 1
    return n


def uses(args, ret, kind):
    return any(a["type"] == kind for a in args) or ret == kind


# ===================================================================================================================== python

def _py(args, ret, cycle, order, solution):
    names = [a["name"] for a in args]
    defs = []
    if uses(args, ret, "ListNode"):
        defs.append("# Definition of a list node:\nclass ListNode:\n    def __init__(self, val=0, next=None):\n        self.val = val\n        self.next = next\n")
    if uses(args, ret, "TreeNode"):
        defs.append("# Definition of a tree node:\nclass TreeNode:\n    def __init__(self, val=0, left=None, right=None):\n        self.val = val\n        self.left = left\n        self.right = right\n")
    stub = "def solve(%s):\n    # Write your code here and return the answer\n    pass\n" % ", ".join(names)
    body = solution.strip("\n") + "\n" if solution is not None else stub
    read = {"int": "_int()", "int[]": "_ints()", "int[][]": "_rows()", "string": "_line()", "string[]": "_words()",
            "ListNode": "_cyclelist()" if cycle else "_list()", "TreeNode": "_tree()"}
    reads = "".join("            %s = %s\n" % (a["name"], read[a["type"]]) for a in args)
    conv = {"ListNode": "_unlist(_answer)", "TreeNode": "_untree(_answer)"}.get(ret, "_answer")
    canon = {"any": "_any(%s)", "deep": "_deep(%s)"}.get(order, "%s") % conv
    foot = '''%s
# %s
import sys
import threading
import time
import traceback

_lines = sys.stdin.read().replace('\\r', '').split('\\n')
_at = 0


def _line():
    global _at
    s = _lines[_at] if _at < len(_lines) else ''
    _at += 1
    return s


def _int():
    s = _line().strip()
    return int(s) if s else 0


def _ints():
    return [int(x) for x in _line().split()]


def _words():
    return _line().split()


def _rows():
    return [_ints() for _ in range(_int())]
''' % (FOOTER_LINE["python"], NOTE)
    if uses(args, ret, "ListNode"):
        foot += '''

def _list():
    dummy = ListNode()
    tail = dummy
    for v in _ints():
        tail.next = ListNode(v)
        tail = tail.next
    return dummy.next


def _cyclelist():
    head = _list()
    pos = _int()
    if pos >= 0 and head:
        tail, cyc, i = head, None, 0
        while tail.next:
            if i == pos:
                cyc = tail
            tail = tail.next
            i += 1
        if i == pos:
            cyc = tail
        if cyc:
            tail.next = cyc
    return head


def _unlist(node):
    out = []
    while node and len(out) <= 2000000:
        out.append(node.val)
        node = node.next
    return out
'''
    if uses(args, ret, "TreeNode"):
        foot += '''

def _tree():
    w = [None if x == 'null' else int(x) for x in _words()]
    if not w or w[0] is None:
        return None
    root = TreeNode(w[0])
    q, h, i = [root], 0, 1
    while h < len(q) and i < len(w):
        n = q[h]
        h += 1
        if i < len(w) and w[i] is not None:
            n.left = TreeNode(w[i])
            q.append(n.left)
        i += 1
        if i < len(w) and w[i] is not None:
            n.right = TreeNode(w[i])
            q.append(n.right)
        i += 1
    return root


def _untree(root):
    out, q, h = [], [root] if root else [], 0
    while h < len(q) and len(out) <= 2000000:
        n = q[h]
        h += 1
        if n is None:
            out.append('null')
            continue
        out.append(n.val)
        q.append(n.left)
        q.append(n.right)
    while out and out[-1] == 'null':
        out.pop()
    return out
'''
    if order:
        foot += '''

def _key(v):
    return (0, v) if isinstance(v, int) and not isinstance(v, bool) else (1, str(v))


def _any(v):
    if not isinstance(v, (list, tuple)):
        return v
    if any(isinstance(x, (list, tuple)) for x in v):
        return sorted((list(r) for r in v), key=lambda r: [_key(x) for x in r])
    return sorted(v, key=_key)


def _deep(v):
    if not isinstance(v, (list, tuple)):
        return v
    return _any([_any(r) if isinstance(r, (list, tuple)) else r for r in v])
'''
    if ret == "double":
        fmt = "    if isinstance(v, float) or isinstance(v, int) and not isinstance(v, bool):\n        return '%.5f' % v\n"
    else:
        fmt = "    if isinstance(v, float):\n        return str(int(v)) if v == int(v) and abs(v) < 1e15 else repr(v)\n"
    foot += '''

def _fmt(v):
    if isinstance(v, bool):
        return 'true' if v else 'false'
    if v is None:
        return 'null'
%s    return str(v)


def _show(v):
    if isinstance(v, (list, tuple)):
        if any(isinstance(x, (list, tuple)) for x in v):
            return '\\n'.join(' '.join(_fmt(x) for x in row) for row in v)
        return ' '.join(_fmt(x) for x in v)
    return _fmt(v)


_failed = []


def _main():
    try:
        _out = sys.stdout
        for _case in range(_int()):
%s            _out.write('\\n%s %%d##\\n' %% _case)
            _out.flush()
            _start = time.perf_counter()
            _answer = solve(%s)
            _ms = (time.perf_counter() - _start) * 1000
            _text = _show(%s)
            _out.write('\\n%s %%d %%.1f##\\n' %% (_case, _ms))
            _out.write(_text + '\\n')
            _out.flush()
    except BaseException:
        traceback.print_exc()
        _failed.append(1)


sys.setrecursionlimit(1000000)
threading.stack_size(256 * 1024 * 1024)
_runner = threading.Thread(target=_main)
_runner.start()
_runner.join()
sys.stdout.flush()
if _failed:
    sys.exit(1)
''' % (fmt, reads, CASE, ", ".join(names), canon, ANSWER)
    return ("\n".join(defs) + "\n\n" if defs else "") + body + "\n\n" + foot


# ================================================================================================================= javascript

def _js(args, ret, cycle, order, solution):
    names = [a["name"] for a in args]
    defs = []
    if uses(args, ret, "ListNode"):
        defs.append("// Definition of a list node:\nclass ListNode {\n  constructor(val = 0, next = null) { this.val = val; this.next = next; }\n}\n")
    if uses(args, ret, "TreeNode"):
        defs.append("// Definition of a tree node:\nclass TreeNode {\n  constructor(val = 0, left = null, right = null) { this.val = val; this.left = left; this.right = right; }\n}\n")
    stub = "function solve(%s) {\n  // Write your code here and return the answer\n  \n}\n" % ", ".join(names)
    body = solution.strip("\n") + "\n" if solution is not None else stub
    read = {"int": "readInt()", "int[]": "readInts()", "int[][]": "readRows()", "string": "readLine()", "string[]": "readWords()",
            "ListNode": "readCycleList()" if cycle else "readList()", "TreeNode": "readTree()"}
    reads = "".join("      const %s = %s;\n" % (a["name"], read[a["type"]]) for a in args)
    conv = {"ListNode": "unlist(answer_)", "TreeNode": "untree(answer_)"}.get(ret, "answer_")
    canon = {"any": "anyOrder(%s)", "deep": "deepOrder(%s)"}.get(order, "%s") % conv
    foot = '''%s
// %s
(() => {
const lines = require('fs').readFileSync(0, 'utf8').replace(/\\r/g, '').split('\\n');
let at = 0;
const readLine = () => (at < lines.length ? lines[at++] : '');
const readInt = () => { const s = readLine().trim(); return s ? Number(s) : 0; };
const readWords = () => readLine().trim().split(/\\s+/).filter(Boolean);
const readInts = () => readWords().map(Number);
const readRows = () => { const k = readInt(); const r = []; for (let i = 0; i < k; i++) r.push(readInts()); return r; };
''' % (FOOTER_LINE["javascript"], NOTE)
    if uses(args, ret, "ListNode"):
        foot += '''const readList = () => { const d = new ListNode(0); let t = d; for (const v of readInts()) { t.next = new ListNode(v); t = t.next; } return d.next; };
const readCycleList = () => {
  const h = readList(); const pos = readInt();
  if (pos >= 0 && h) { let t = h, c = null, i = 0; while (t.next) { if (i === pos) c = t; t = t.next; i++; } if (i === pos) c = t; if (c) t.next = c; }
  return h;
};
const unlist = node => { const out = []; while (node && out.length <= 2000000) { out.push(node.val); node = node.next; } return out; };
'''
    if uses(args, ret, "TreeNode"):
        foot += '''const readTree = () => {
  const w = readWords().map(x => (x === 'null' ? null : Number(x)));
  if (!w.length || w[0] === null) return null;
  const root = new TreeNode(w[0]); const q = [root]; let i = 1, h = 0;
  while (h < q.length && i < w.length) {
    const n = q[h++];
    if (i < w.length && w[i] !== null) { n.left = new TreeNode(w[i]); q.push(n.left); } i++;
    if (i < w.length && w[i] !== null) { n.right = new TreeNode(w[i]); q.push(n.right); } i++;
  }
  return root;
};
const untree = root => {
  const out = []; const q = root ? [root] : [];
  for (let h = 0; h < q.length && out.length <= 2000000; h++) {
    const n = q[h];
    if (n === null || n === undefined) { out.push('null'); continue; }
    out.push(n.val); q.push(n.left === undefined ? null : n.left); q.push(n.right === undefined ? null : n.right);
  }
  while (out.length && out[out.length - 1] === 'null') out.pop();
  return out;
};
'''
    if order:
        foot += '''const cmpItem = (a, b) => {
  const na = typeof a === 'number', nb = typeof b === 'number';
  if (na && nb) return a - b;
  if (na !== nb) return na ? -1 : 1;
  const sa = String(a), sb = String(b); return sa < sb ? -1 : sa > sb ? 1 : 0;
};
const cmpRow = (a, b) => { for (let i = 0; i < Math.min(a.length, b.length); i++) { const c = cmpItem(a[i], b[i]); if (c) return c; } return a.length - b.length; };
const anyOrder = v => (!Array.isArray(v) ? v : v.some(Array.isArray) ? v.map(r => (Array.isArray(r) ? r.slice() : [r])).sort(cmpRow) : v.slice().sort(cmpItem));
const deepOrder = v => (!Array.isArray(v) ? v : anyOrder(v.map(r => (Array.isArray(r) ? anyOrder(r) : r))));
'''
    num = "typeof v === 'number' ? v.toFixed(5) : " if ret == "double" else ""
    foot += '''const fmt = v => (v === null || v === undefined ? 'null' : %sString(v));
const show = v => (Array.isArray(v) ? (v.some(Array.isArray) ? v.map(r => (Array.isArray(r) ? r.map(fmt).join(' ') : fmt(r))).join('\\n') : v.map(fmt).join(' ')) : fmt(v));
const T_ = readInt();
for (let c_ = 0; c_ < T_; c_++) {
  process.stdout.write('\\n%s ' + c_ + '##\\n');
  {
%s      const start_ = process.hrtime();
      const answer_ = solve(%s);
      const took_ = process.hrtime(start_);
      const text_ = show(%s);
      process.stdout.write('\\n%s ' + c_ + ' ' + (took_[0] * 1000 + took_[1] / 1e6).toFixed(1) + '##\\n' + text_ + '\\n');
  }
}
})();
''' % (num, CASE, reads, ", ".join(names), canon, ANSWER)
    return ("\n".join(defs) + "\n" if defs else "") + body + "\n" + foot


# ======================================================================================================================= java

J_TYPE = {"int": "int", "long": "long", "double": "double", "bool": "boolean", "string": "String", "int[]": "int[]",
          "string[]": "String[]", "int[][]": "int[][]", "string[][]": "String[][]", "ListNode": "ListNode", "TreeNode": "TreeNode"}
J_DEFAULT = {"int": "0", "long": "0", "double": "0", "bool": "false", "string": '""', "int[]": "new int[0]",
             "string[]": "new String[0]", "int[][]": "new int[0][]", "string[][]": "new String[0][]", "ListNode": "null", "TreeNode": "null"}


def _java(args, ret, cycle, order, solution):
    params = ", ".join("%s %s" % (J_TYPE[a["type"]], a["name"]) for a in args)
    defs = ""
    if uses(args, ret, "ListNode"):
        defs += "    // Definition of a list node:\n    static class ListNode {\n        int val;\n        ListNode next;\n        ListNode(int val) { this.val = val; }\n    }\n\n"
    if uses(args, ret, "TreeNode"):
        defs += "    // Definition of a tree node:\n    static class TreeNode {\n        int val;\n        TreeNode left, right;\n        TreeNode(int val) { this.val = val; }\n    }\n\n"
    stub = "    static %s solve(%s) {\n        // Write your code here and return the answer\n        return %s;\n    }\n" % (J_TYPE[ret], params, J_DEFAULT[ret])
    if solution is not None:
        body = "\n".join(("    " + l) if l.strip() else "" for l in solution.strip("\n").split("\n")) + "\n"
    else:
        body = stub
    read = {"int": "readInt()", "int[]": "readInts()", "int[][]": "readRows()", "string": "readLine()", "string[]": "readWords()",
            "ListNode": "readCycleList()" if cycle else "readList()", "TreeNode": "buildTree(readTree())"}
    reads = "".join("            %s %s = %s;\n" % (J_TYPE[a["type"]], a["name"], read[a["type"]]) for a in args)
    if ret == "ListNode":
        text = "showList(answer_)"
    elif ret == "TreeNode":
        text = "showTree(answer_)"
    elif order and ret in ("int[]", "string[]", "int[][]", "string[][]"):
        text = "show(%s(answer_))" % ("anyOrder" if order == "any" or ret in ("int[]", "string[]") else "deepOrder")
    else:
        text = "show(answer_)"
    foot = '''%s
    // %s
    static List<String> lines = new ArrayList<>();
    static int at = 0;
    static boolean failed = false;

    public static void main(String[] args) throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in), 1 << 16);
        for (String l = in.readLine(); l != null; l = in.readLine()) lines.add(l);
        Thread runner = new Thread(null, () -> {
            try { runAll(); } catch (Throwable e) { System.out.flush(); e.printStackTrace(); failed = true; }
        }, "solve", 1L << 28);
        runner.start();
        runner.join();
        System.out.flush();
        if (failed) System.exit(1);
    }

    static void runAll() {
        int cases_ = readInt();
        for (int c_ = 0; c_ < cases_; c_++) {
%s            System.out.print("\\n%s " + c_ + "##\\n");
            System.out.flush();
            long start_ = System.nanoTime();
            %s answer_ = solve(%s);
            long took_ = System.nanoTime() - start_;
            String text_ = %s;
            System.out.print("\\n%s " + c_ + " " + String.format(Locale.ROOT, "%%.1f", took_ / 1e6) + "##\\n" + text_ + "\\n");
            System.out.flush();
        }
    }

    static String readLine() { return at < lines.size() ? lines.get(at++) : ""; }
    static int readInt() { String s = readLine().trim(); return s.isEmpty() ? 0 : Integer.parseInt(s); }
    static String[] readWords() {
        String s = readLine(); int n = s.length(); List<String> w = new ArrayList<>();
        for (int i = 0; i < n; ) {
            while (i < n && s.charAt(i) <= ' ') i++;
            int j = i; while (j < n && s.charAt(j) > ' ') j++;
            if (j > i) w.add(s.substring(i, j));
            i = j;
        }
        return w.toArray(new String[0]);
    }
    static int[] readInts() {
        String s = readLine(); int n = s.length(), count = 0;
        for (int i = 0; i < n; ) { while (i < n && s.charAt(i) <= ' ') i++; if (i >= n) break; count++; while (i < n && s.charAt(i) > ' ') i++; }
        int[] a = new int[count]; int k = 0;
        for (int i = 0; i < n; ) {
            while (i < n && s.charAt(i) <= ' ') i++;
            if (i >= n) break;
            boolean neg = s.charAt(i) == '-'; if (neg || s.charAt(i) == '+') i++;
            long v = 0; while (i < n && s.charAt(i) > ' ') { v = v * 10 + (s.charAt(i) - '0'); i++; }
            a[k++] = (int) (neg ? -v : v);
        }
        return a;
    }
    static int[][] readRows() { int k = readInt(); int[][] r = new int[k][]; for (int i = 0; i < k; i++) r[i] = readInts(); return r; }

    static String show(int v) { return String.valueOf(v); }
    static String show(long v) { return String.valueOf(v); }
    static String show(boolean v) { return String.valueOf(v); }
    static String show(String v) { return v == null ? "null" : v; }
    static String show(double v) { return %s; }
    static String show(int[] v) { if (v == null) return "null"; StringBuilder b = new StringBuilder(); for (int i = 0; i < v.length; i++) { if (i > 0) b.append(' '); b.append(v[i]); } return b.toString(); }
    static String show(String[] v) { if (v == null) return "null"; StringBuilder b = new StringBuilder(); for (int i = 0; i < v.length; i++) { if (i > 0) b.append(' '); b.append(v[i]); } return b.toString(); }
    static String show(int[][] v) { if (v == null) return "null"; StringBuilder b = new StringBuilder(); for (int i = 0; i < v.length; i++) { if (i > 0) b.append('\\n'); b.append(show(v[i])); } return b.toString(); }
    static String show(String[][] v) { if (v == null) return "null"; StringBuilder b = new StringBuilder(); for (int i = 0; i < v.length; i++) { if (i > 0) b.append('\\n'); b.append(show(v[i])); } return b.toString(); }
''' % (FOOTER_LINE["java"], NOTE, reads, CASE, J_TYPE[ret], ", ".join(a["name"] for a in args), text, ANSWER,
       'String.format(Locale.ROOT, "%.5f", v)' if ret == "double"
       else 'v == Math.rint(v) && Math.abs(v) < 1e15 ? String.valueOf((long) v) : String.valueOf(v)')
    if uses(args, ret, "ListNode"):
        foot += '''
    static ListNode readList() { ListNode d = new ListNode(0), t = d; for (int v : readInts()) { t.next = new ListNode(v); t = t.next; } return d.next; }
    static ListNode readCycleList() {
        ListNode h = readList(); int pos = readInt();
        if (pos >= 0 && h != null) { ListNode t = h, c = null; int i = 0; while (t.next != null) { if (i == pos) c = t; t = t.next; i++; } if (i == pos) c = t; if (c != null) t.next = c; }
        return h;
    }
    static String showList(ListNode n) { StringBuilder b = new StringBuilder(); int k = 0; for (; n != null && k <= 2000000; n = n.next, k++) { if (k > 0) b.append(' '); b.append(n.val); } return b.toString(); }
'''
    if uses(args, ret, "TreeNode"):
        foot += '''
    static Integer[] readTree() { String[] w = readWords(); Integer[] t = new Integer[w.length]; for (int i = 0; i < w.length; i++) t[i] = w[i].equals("null") ? null : Integer.valueOf(w[i]); return t; }
    static TreeNode buildTree(Integer[] w) {
        if (w.length == 0 || w[0] == null) return null;
        TreeNode root = new TreeNode(w[0]);
        List<TreeNode> q = new ArrayList<>(); q.add(root);
        int i = 1, h = 0;
        while (h < q.size() && i < w.length) {
            TreeNode n = q.get(h++);
            if (i < w.length && w[i] != null) { n.left = new TreeNode(w[i]); q.add(n.left); } i++;
            if (i < w.length && w[i] != null) { n.right = new TreeNode(w[i]); q.add(n.right); } i++;
        }
        return root;
    }
    static String showTree(TreeNode root) {
        List<String> out = new ArrayList<>();
        if (root != null) {
            List<TreeNode> q = new ArrayList<>(); q.add(root);
            for (int h = 0; h < q.size() && out.size() <= 2000000; h++) {
                TreeNode n = q.get(h);
                if (n == null) { out.add("null"); continue; }
                out.add(String.valueOf(n.val)); q.add(n.left); q.add(n.right);
            }
            while (!out.isEmpty() && out.get(out.size() - 1).equals("null")) out.remove(out.size() - 1);
        }
        return String.join(" ", out);
    }
'''
    if order:
        foot += '''
    static int[] anyOrder(int[] v) { if (v == null) return null; int[] c = v.clone(); Arrays.sort(c); return c; }
    static String[] anyOrder(String[] v) { if (v == null) return null; String[] c = v.clone(); Arrays.sort(c); return c; }
    static int cmpRow(int[] a, int[] b) { for (int i = 0; i < Math.min(a.length, b.length); i++) if (a[i] != b[i]) return Integer.compare(a[i], b[i]); return a.length - b.length; }
    static int cmpRow(String[] a, String[] b) { for (int i = 0; i < Math.min(a.length, b.length); i++) { int c = a[i].compareTo(b[i]); if (c != 0) return c; } return a.length - b.length; }
    static int[][] anyOrder(int[][] v) { if (v == null) return null; int[][] c = v.clone(); Arrays.sort(c, (a, b) -> cmpRow(a, b)); return c; }
    static String[][] anyOrder(String[][] v) { if (v == null) return null; String[][] c = v.clone(); Arrays.sort(c, (a, b) -> cmpRow(a, b)); return c; }
    static int[][] deepOrder(int[][] v) { if (v == null) return null; int[][] c = new int[v.length][]; for (int i = 0; i < v.length; i++) c[i] = anyOrder(v[i]); return anyOrder(c); }
    static String[][] deepOrder(String[][] v) { if (v == null) return null; String[][] c = new String[v.length][]; for (int i = 0; i < v.length; i++) c[i] = anyOrder(v[i]); return anyOrder(c); }
'''
    return "import java.util.*;\nimport java.io.*;\n\npublic class Main {\n\n" + defs + body + "\n" + foot + "}\n"


# ======================================================================================================================== cpp

C_TYPE = {"int": "int", "long": "long long", "double": "double", "bool": "bool", "string": "string", "int[]": "vector<int>",
          "string[]": "vector<string>", "int[][]": "vector<vector<int>>", "string[][]": "vector<vector<string>>",
          "ListNode": "ListNode*", "TreeNode": "TreeNode*"}
C_PARAM = {"int": "int", "string": "string", "int[]": "vector<int>&", "string[]": "vector<string>&", "int[][]": "vector<vector<int>>&",
           "ListNode": "ListNode*", "TreeNode": "TreeNode*"}
C_DEFAULT = {"int": "0", "long": "0", "double": "0", "bool": "false", "string": '""', "int[]": "{}", "string[]": "{}",
             "int[][]": "{}", "string[][]": "{}", "ListNode": "nullptr", "TreeNode": "nullptr"}


def _cpp(args, ret, cycle, order, solution):
    params = ", ".join("%s %s" % (C_PARAM[a["type"]], a["name"]) for a in args)
    defs = ""
    if uses(args, ret, "ListNode"):
        defs += "// Definition of a list node:\nstruct ListNode {\n    int val;\n    ListNode* next;\n    ListNode(int x) : val(x), next(nullptr) {}\n};\n\n"
    if uses(args, ret, "TreeNode"):
        defs += "// Definition of a tree node:\nstruct TreeNode {\n    int val;\n    TreeNode* left;\n    TreeNode* right;\n    TreeNode(int x) : val(x), left(nullptr), right(nullptr) {}\n};\n\n"
    stub = "%s solve(%s) {\n    // Write your code here and return the answer\n    return %s;\n}\n" % (C_TYPE[ret], params, C_DEFAULT[ret])
    body = solution.strip("\n") + "\n" if solution is not None else stub
    read = {"int": "readInt()", "int[]": "readInts()", "int[][]": "readRows()", "string": "readLine()", "string[]": "readWords()",
            "ListNode": "readCycleList()" if cycle else "readList()", "TreeNode": "readTree()"}
    reads = "".join("        %s %s = %s;\n" % (C_TYPE[a["type"]], a["name"], read[a["type"]]) for a in args)
    if ret == "ListNode":
        text = "showList(answer_)"
    elif ret == "TreeNode":
        text = "showTree(answer_)"
    elif order and ret in ("int[]", "string[]", "int[][]", "string[][]"):
        text = "show(%s(answer_))" % ("anyOrder" if order == "any" or ret in ("int[]", "string[]") else "deepOrder")
    else:
        text = "show(answer_)"
    dbl = 'char b[64]; snprintf(b, sizeof b, "%.5f", v); return b;' if ret == "double" \
        else 'ostringstream o; o << setprecision(15) << v; return o.str();'
    foot = '''%s
// %s
vector<string> LINES;
size_t AT = 0;
string readLine() { return AT < LINES.size() ? LINES[AT++] : string(); }
int readInt() { stringstream s(readLine()); int v = 0; s >> v; return v; }
vector<string> readWords() { stringstream s(readLine()); vector<string> v; string w; while (s >> w) v.push_back(w); return v; }
vector<int> readInts() {
    const string& l = readLine(); vector<int> v; size_t i = 0, n = l.size();
    while (i < n) {
        while (i < n && isspace((unsigned char) l[i])) i++;
        if (i >= n) break;
        size_t j = i; while (j < n && !isspace((unsigned char) l[j])) j++;
        v.push_back(stoi(l.substr(i, j - i))); i = j;
    }
    return v;
}
vector<vector<int>> readRows() { int k = readInt(); vector<vector<int>> r; for (int i = 0; i < k; i++) r.push_back(readInts()); return r; }

string show(int v) { return to_string(v); }
string show(long long v) { return to_string(v); }
string show(bool v) { return v ? "true" : "false"; }
string show(const string& v) { return v; }
string show(double v) { %s }
template <class T> string show(const vector<T>& v) { string out; for (size_t i = 0; i < v.size(); i++) { if (i) out += ' '; out += show(v[i]); } return out; }
template <class T> string show(const vector<vector<T>>& v) { string out; for (size_t i = 0; i < v.size(); i++) { if (i) out += '\\n'; out += show(v[i]); } return out; }
''' % (FOOTER_LINE["cpp"], NOTE, dbl)
    if uses(args, ret, "ListNode"):
        foot += '''ListNode* readList() { ListNode d(0); ListNode* t = &d; for (int v : readInts()) { t->next = new ListNode(v); t = t->next; } return d.next; }
ListNode* readCycleList() {
    ListNode* h = readList(); int pos = readInt();
    if (pos >= 0 && h) { ListNode* t = h; ListNode* c = nullptr; int i = 0; while (t->next) { if (i == pos) c = t; t = t->next; i++; } if (i == pos) c = t; if (c) t->next = c; }
    return h;
}
string showList(ListNode* n) { string out; int k = 0; for (; n && k <= 2000000; n = n->next, k++) { if (k) out += ' '; out += to_string(n->val); } return out; }
'''
    if uses(args, ret, "TreeNode"):
        foot += '''TreeNode* readTree() {
    vector<string> w = readWords();
    if (w.empty() || w[0] == "null") return nullptr;
    TreeNode* root = new TreeNode(stoi(w[0])); vector<TreeNode*> q{root}; size_t i = 1, h = 0;
    while (h < q.size() && i < w.size()) {
        TreeNode* n = q[h++];
        if (i < w.size() && w[i] != "null") { n->left = new TreeNode(stoi(w[i])); q.push_back(n->left); } i++;
        if (i < w.size() && w[i] != "null") { n->right = new TreeNode(stoi(w[i])); q.push_back(n->right); } i++;
    }
    return root;
}
string showTree(TreeNode* root) {
    vector<string> out;
    if (root) {
        vector<TreeNode*> q{root};
        for (size_t h = 0; h < q.size() && out.size() <= 2000000; h++) {
            TreeNode* n = q[h];
            if (!n) { out.push_back("null"); continue; }
            out.push_back(to_string(n->val)); q.push_back(n->left); q.push_back(n->right);
        }
        while (!out.empty() && out.back() == "null") out.pop_back();
    }
    string s; for (size_t i = 0; i < out.size(); i++) { if (i) s += ' '; s += out[i]; } return s;
}
'''
    if order:
        foot += '''template <class T> vector<T> anyOrder(vector<T> v) { sort(v.begin(), v.end()); return v; }
template <class T> vector<vector<T>> deepOrder(vector<vector<T>> v) { for (auto& r : v) sort(r.begin(), r.end()); sort(v.begin(), v.end()); return v; }
'''
    foot += '''
int main() {
    for (string l; getline(cin, l);) { if (!l.empty() && l.back() == '\\r') l.pop_back(); LINES.push_back(l); }
    int cases_ = readInt();
    for (int c_ = 0; c_ < cases_; c_++) {
%s        printf("\\n%s %%d##\\n", c_);
        fflush(stdout);
        auto start_ = chrono::steady_clock::now();
        %s answer_ = solve(%s);
        double took_ = chrono::duration<double, milli>(chrono::steady_clock::now() - start_).count();
        string text_ = %s;
        cout << flush;
        printf("\\n%s %%d %%.1f##\\n", c_, took_);
        fputs(text_.c_str(), stdout);
        fputc('\\n', stdout);
        fflush(stdout);
    }
    return 0;
}
''' % (reads, CASE, C_TYPE[ret], ", ".join(a["name"] for a in args), text, ANSWER)
    return "#include <bits/stdc++.h>\nusing namespace std;\n\n" + defs + body + "\n" + foot


_BUILDERS = {"python": _py, "javascript": _js, "java": _java, "cpp": _cpp}


def check_signature(args, ret, order=None):
    errors = []
    if not args or len(args) > 5:
        errors.append("solve() takes 1 to 5 parameters")
    for a in args:
        if a.get("type") not in ARG_TYPES:
            errors.append("parameter %s: type %r is not one of %s" % (a.get("name"), a.get("type"), ", ".join(ARG_TYPES)))
    if ret not in RETURN_TYPES:
        errors.append("return type %r is not one of %s" % (ret, ", ".join(RETURN_TYPES)))
    if order not in ORDERS:
        errors.append("answerOrder is null, 'any' or 'deep'")
    if order and ret not in ("int[]", "string[]", "int[][]", "string[][]"):
        errors.append("answerOrder needs a list return type")
    return errors


def program(language, args, ret, cycle=False, order=None, solution=None):
    """The starter (solution None) or the starter with this solve() (and its helpers) in place of the empty one."""
    return _BUILDERS[language](args, ret, cycle, order, solution)


def starters(args, ret, cycle=False, order=None):
    return {l: program(l, args, ret, cycle, order) for l in LANGUAGES}


def batch_input(cases):
    """stdin for a batch: the count, then every case. A case is its lines joined by line breaks, exactly as stored: a case whose
    last parameter is empty ends with a line break, which must not be stripped, or the next case would be read out of place."""
    return str(len(cases)) + "\n" + "".join(c + "\n" for c in cases)


def parse_output(stdout, count):
    """Per case: dict(started, finished, printed, answer, ms). Cases after the one that stopped are started=False."""
    out = (stdout or "").replace("\r\n", "\n")
    res = []
    pos = 0
    for i in range(count):
        mark = "\n%s %d##\n" % (CASE, i)
        at = out.find(mark, pos)
        if at < 0 and pos == 0 and out.startswith(mark[1:]):
            at, mark = 0, mark[1:]
        if at < 0:
            res.append(dict(started=False, finished=False, printed="", answer="", ms=None))
            continue
        start = at + len(mark)
        nxt = out.find("\n%s %d##\n" % (CASE, i + 1), start)
        seg = out[start:] if nxt < 0 else out[start:nxt]
        amark = "\n%s %d " % (ANSWER, i)
        a = seg.rfind(amark)
        if a < 0:
            res.append(dict(started=True, finished=False, printed=seg, answer="", ms=None))
        else:
            end = seg.find("##\n", a + len(amark))
            ms = None
            try:
                ms = float(seg[a + len(amark):end])
            except ValueError:
                pass
            answer = seg[end + 3:] if end >= 0 else ""
            if answer.endswith("\n"):
                answer = answer[:-1]
            res.append(dict(started=True, finished=end >= 0, printed=seg[:a], answer=answer, ms=ms))
        pos = start
    return res


def normalize(s):
    """What the judge compares: trailing spaces on each line and trailing blank lines do not count."""
    return "\n".join(l.rstrip() for l in (s or "").replace("\r\n", "\n").split("\n")).rstrip("\n").rstrip()
