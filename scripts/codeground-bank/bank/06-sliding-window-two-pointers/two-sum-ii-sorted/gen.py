B = 10 ** 9


def unique_pair(vals, target):
    s = set(vals)
    return sum(1 for x in vals if target - x in s and x < target - x) == 1


def make(rng, n, lo, hi, where=None):
    while True:
        vals = sorted(rng.sample(range(lo, hi + 1), n))
        if where == "end":
            i, j = n - 2, n - 1
        elif where == "start":
            i, j = 0, 1
        elif where == "outer":
            i, j = 0, n - 1
        else:
            i, j = sorted(rng.sample(range(n), 2))
        t = vals[i] + vals[j]
        if -B <= t <= B and unique_pair(vals, t):
            return vals, t


def generate(rng, h):
    tests = [h.case([1, 2], 3), h.case([-B, B], 0), h.case([-B, 0], -B), h.case([0, B], B), h.case([2, 7, 11, 15], 9),
             h.case([-3, -1, 0, 4, 9], 13), h.case([-5, -4, 1, 2], -9), h.case([1, 3, 5, 8], 9), h.case([-10, -2, 3, 7], -7),
             h.case([0, 5], 5), h.case([-B, -B + 1, B - 1, B], 1), h.case([-B, -2, -1, B], -3)]
    for _ in range(25):
        n = rng.randint(2, 10)
        vals, t = make(rng, n, -30, 30, rng.choice([None, None, "end", "start", "outer"]))
        tests.append(h.case(vals, t))
    for _ in range(6):
        n = rng.randint(2, 10)
        vals, t = make(rng, n, -B, B)
        tests.append(h.case(vals, t))
    tests += [h.case([1, 1], 2), h.case([-1, 0, 0, 3], 0), h.case([1, 2, 2, 9], 4), h.case([-4, -4, 0, 8], -8),
              h.case([0, 5, 5, 7], 10)]
    for _ in range(8):  # repeated values
        while True:
            n = rng.randint(2, 10)
            vals = h.sorted_ints(rng, n, -8, 8)
            i, j = sorted(rng.sample(range(n), 2))
            t = vals[i] + vals[j]
            if sum(1 for a in range(n) for b in range(a + 1, n) if vals[a] + vals[b] == t) == 1:
                break
        tests.append(h.case(vals, t))
    for _ in range(8):
        n = rng.randint(100, 1000)
        w = rng.choice([None, "end", "start"])
        vals, t = make(rng, n, -B, B) if w is None else make(rng, n, -B // 2, B // 2, w)
        tests.append(h.case(vals, t))
    N = 3 * 10 ** 4
    for where in ("end", "start", None):
        vals, t = make(rng, N, -B // 2, B // 2, where)
        tests.append(h.stress(h.case(vals, t)))
    return tests
