def _k(rng, vals, mode):
    if mode == "true" and len(vals) >= 2:
        a, b = rng.sample(vals, 2)
        return a + b
    if mode == "twice":
        return 2 * rng.choice(vals)
    return rng.randint(-20000, 20000)


def generate(rng, h):
    t = h.tree
    tests = [h.case(t([1]), 2), h.case(t([1]), 1), h.case(t([2, 1]), 3), h.case(t([2, 1]), 2), h.case(t([2, None, 3]), 5),
             h.case(t([5, 3, 6, 2, 4, None, 7]), 9), h.case(t([5, 3, 6, 2, 4, None, 7]), 28), h.case(t([5, 3, 6, 2, 4, None, 7]), 10),
             h.case(t([0, -1, 1]), 0), h.case(t([10000, 9999]), 19999), h.case(t([10000, 9999]), 20000),
             h.case(t([-10000, None, -9999]), -19999), h.case(t([-10000, None, 10000]), 0), h.case(t([1, None, 3]), -20000)]
    for i in range(30):
        n = rng.randint(2, 10)
        vals = h.distinct(rng, n, -30, 30)
        tests.append(h.case(h.bst(vals), _k(rng, vals, ("true", "twice", "rand")[i % 3])))
    for i in range(12):
        n = rng.randint(50, 2000)
        vals = h.distinct(rng, n, -10000, 10000)
        tree = h.bst(vals) if i % 3 else h.balanced_bst(sorted(vals))
        tests.append(h.case(tree, _k(rng, vals, ("true", "twice", "rand")[i % 3])))
    vals = h.distinct(rng, 10000, -10000, 10000)
    tests.append(h.stress(h.case(h.bst(vals), 20000)))
    vals = h.distinct(rng, 10000, -10000, 10000)
    a, b = rng.sample(vals, 2)
    tests.append(h.stress(h.case(h.balanced_bst(sorted(vals)), a + b)))
    vals = sorted(h.distinct(rng, 5000, 0, 10000))
    tests.append(h.stress(h.case(h.bst(vals), 2 * vals[-1] - 1 if vals[-1] - 1 not in set(vals) else 20000)))
    vals = sorted(h.distinct(rng, 5000, -10000, 0), reverse=True)
    tests.append(h.stress(h.case(h.bst(vals), vals[-1] + vals[-2])))
    return tests
