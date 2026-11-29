"""
Helpers for test generators (bank/<topic>/<problem>/gen.py). A generator is

    def generate(rng, h):
        return [h.case(...), h.case(...), h.stress(h.case(...)), ...]

rng is a seeded random.Random (the same tests on every build); h is this module. Each item is one test's input: a string, or a
string wrapped by h.stress() for tests at the largest sizes (a naive solution must time out on at least one of those, and brute.py
is not run on them). Build each input with h.case(), giving one value per solve() parameter, in order:

    h.case(5, [1, 2, 3], "hello", ["ab", "cd"], [[1, 2], [3]], h.tree([1, None, 2]), h.lst([1, 2, 3]), h.cyc([1, 2, 3], 0))
      int      int[]      string    string[]       int[][]           TreeNode            ListNode          ListNode with cycle

The input format is exactly what the starters read, so a case is always readable.
"""
import random as _random

INT_MIN, INT_MAX = -2 ** 31, 2 ** 31 - 1


class Stress(str):
    """A test at the largest sizes."""


class _Tree(list):
    pass


class _List(list):
    pass


class _Cycle:
    def __init__(self, values, pos):
        self.values, self.pos = list(values), pos


def stress(text):
    return Stress(text)


def tree(level_order):
    """A tree from its level order with None for missing children (as LeetCode writes trees)."""
    return _Tree(level_order)


def lst(values):
    return _List(values)


def cyc(values, pos):
    """A linked list whose last node links to index pos (-1: no cycle). Only for problems with "cycle": true."""
    return _Cycle(values, pos)


def _line(v):
    if isinstance(v, bool):
        raise TypeError("booleans are not inputs; use 0 / 1")
    if isinstance(v, int):
        _int32(v)
        return str(v)
    if isinstance(v, str):
        if "\n" in v or "\r" in v:
            raise ValueError("a string input cannot contain a line break")
        return v
    if isinstance(v, _Tree):
        while v and v[-1] is None:
            v = _Tree(v[:-1])
        return " ".join("null" if x is None else str(_int32(x)) for x in v)
    if isinstance(v, _Cycle):
        return " ".join(str(_int32(x)) for x in v.values) + "\n" + str(v.pos)
    if isinstance(v, (list, tuple)):
        if v and all(isinstance(r, (list, tuple)) for r in v):  # int[][]
            return str(len(v)) + "".join("\n" + " ".join(str(_int32(x)) for x in r) for r in v)
        if all(isinstance(x, int) and not isinstance(x, bool) for x in v):
            return " ".join(str(_int32(x)) for x in v)
        if all(isinstance(x, str) for x in v):
            for x in v:
                if not x or any(c.isspace() for c in x):
                    raise ValueError("a string[] item cannot be empty or contain spaces: %r" % x)
            return " ".join(v)
        raise TypeError("mixed list: %r" % (v[:5],))
    raise TypeError("unsupported value %r" % (v,))


def _int32(x):
    if not isinstance(x, int) or isinstance(x, bool) or x < INT_MIN or x > INT_MAX:
        raise ValueError("integer out of 32-bit range: %r" % (x,))
    return x


def case(*values):
    """One test input: one value per parameter. An empty int[][] is written as rows([])."""
    return "\n".join(_line(v) for v in values)


def rows(matrix):
    """An int[][] value, also when it is empty or has empty rows (case() cannot tell [] apart from an empty int[])."""
    return _Rows(matrix)


class _Rows(list):
    pass


_plain_line = _line


def _line(v):  # noqa: F811 (int[][] given with rows())
    if isinstance(v, _Rows):
        return str(len(v)) + "".join("\n" + " ".join(str(_int32(x)) for x in r) for r in v)
    return _plain_line(v)


# ------------------------------------------------------------------------------------------------------------ random values

def ints(rng, n, lo, hi):
    return [rng.randint(lo, hi) for _ in range(n)]


def distinct(rng, n, lo, hi):
    return rng.sample(range(lo, hi + 1), n)


def sorted_ints(rng, n, lo, hi, unique=False):
    return sorted(distinct(rng, n, lo, hi) if unique else ints(rng, n, lo, hi))


def perm(rng, n, start=1):
    p = list(range(start, start + n))
    rng.shuffle(p)
    return p


def word(rng, n, alphabet="abcdefghijklmnopqrstuvwxyz"):
    return "".join(rng.choice(alphabet) for _ in range(n))


def matrix(rng, r, c, lo, hi):
    return [[rng.randint(lo, hi) for _ in range(c)] for _ in range(r)]


def grid(rng, r, c, p_one=0.5):
    return [[1 if rng.random() < p_one else 0 for _ in range(c)] for _ in range(r)]


def random_tree(rng, n, lo=-1000, hi=1000, shape="random", values=None):
    """Level order (with None) of a binary tree of n nodes. shape: random, left, right (a path), complete, zigzag.
    Keep n at most a few thousand for 'left' / 'right' / 'zigzag' (recursion depth in JavaScript)."""
    if n == 0:
        return tree([])
    vals = list(values) if values is not None else [rng.randint(lo, hi) for _ in range(n)]
    nodes = [{"v": vals[i], "l": None, "r": None} for i in range(n)]
    if shape == "complete":
        for i in range(n):
            if 2 * i + 1 < n:
                nodes[i]["l"] = 2 * i + 1
            if 2 * i + 2 < n:
                nodes[i]["r"] = 2 * i + 2
    elif shape in ("left", "right", "zigzag"):
        for i in range(n - 1):
            side = "l" if shape == "left" or (shape == "zigzag" and i % 2 == 0) else "r"
            nodes[i][side] = i + 1
    else:
        free = [(0, "l"), (0, "r")]
        for i in range(1, n):
            k = rng.randrange(len(free))
            p, side = free[k]
            free[k] = free[-1]
            free.pop()
            nodes[p][side] = i
            free.append((i, "l"))
            free.append((i, "r"))
    return tree(_level(nodes))


def _level(nodes):
    out, q, h = [], [0], 0
    while h < len(q):
        i = q[h]
        h += 1
        if i is None:
            out.append(None)
            continue
        out.append(nodes[i]["v"])
        q.append(nodes[i]["l"])
        q.append(nodes[i]["r"])
    while out and out[-1] is None:
        out.pop()
    return out


def bst(values):
    """Level order of the BST made by inserting values in this order (duplicates skipped)."""
    nodes, root = [], None
    for v in values:
        if root is None:
            nodes.append({"v": v, "l": None, "r": None})
            root = 0
            continue
        i = root
        while True:
            if v == nodes[i]["v"]:
                break
            side = "l" if v < nodes[i]["v"] else "r"
            if nodes[i][side] is None:
                nodes.append({"v": v, "l": None, "r": None})
                nodes[i][side] = len(nodes) - 1
                break
            i = nodes[i][side]
    return tree(_level(nodes) if nodes else [])


def balanced_bst(sorted_values):
    """Level order of the height-balanced BST of these sorted distinct values."""
    nodes = []

    def build(lo, hi):
        if lo > hi:
            return None
        mid = (lo + hi) // 2
        nodes.append({"v": sorted_values[mid], "l": None, "r": None})
        i = len(nodes) - 1
        nodes[i]["l"] = build(lo, mid - 1)
        nodes[i]["r"] = build(mid + 1, hi)
        return i

    build(0, len(sorted_values) - 1)
    return tree(_level(nodes) if nodes else [])


def edges(rng, n, m, directed=False, self_loops=False, base=0):
    """m distinct edges on nodes base..base+n-1 as [u, v] rows."""
    seen, out = set(), []
    limit = n * (n - 1) // (1 if directed else 2) + (n if self_loops else 0)
    m = min(m, limit)
    while len(out) < m:
        u, v = rng.randrange(n), rng.randrange(n)
        if u == v and not self_loops:
            continue
        k = (u, v) if directed else (min(u, v), max(u, v))
        if k in seen:
            continue
        seen.add(k)
        out.append([u + base, v + base])
    return out


def tree_edges(rng, n, base=0):
    """n - 1 edges of a random tree on nodes base..base+n-1."""
    return [[rng.randrange(i) + base, i + base] for i in range(1, n)]


def connected_edges(rng, n, m, base=0):
    """A connected undirected graph: a random spanning tree plus extra distinct edges, m >= n - 1 in total."""
    out = tree_edges(rng, n, base)
    seen = {(min(u, v), max(u, v)) for u, v in out}
    limit = n * (n - 1) // 2
    while len(out) < min(m, limit):
        u, v = rng.randrange(n) + base, rng.randrange(n) + base
        if u == v or (min(u, v), max(u, v)) in seen:
            continue
        seen.add((min(u, v), max(u, v)))
        out.append([u, v])
    return out


def dag_edges(rng, n, m, base=0):
    order = list(range(n))
    rng.shuffle(order)
    seen, out = set(), []
    m = min(m, n * (n - 1) // 2)
    while len(out) < m:
        a, b = sorted(rng.sample(range(n), 2))
        k = (order[a], order[b])
        if k in seen:
            continue
        seen.add(k)
        out.append([k[0] + base, k[1] + base])
    return out


def weighted(rng, edge_list, lo, hi):
    return [[u, v, rng.randint(lo, hi)] for u, v in edge_list]


def new_rng(seed):
    return _random.Random(seed)
