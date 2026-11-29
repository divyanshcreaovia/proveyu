def generate(rng, h):
    t = h.tree
    ex = t([1, 5, 3, None, 4, 10, 6, 9, 2])
    tests = [h.case(t([1]), 1), h.case(t([1, 2]), 1), h.case(t([1, 2]), 2), h.case(ex, 3), h.case(ex, 1), h.case(ex, 2),
             h.case(t([1, 2, 3, 4, 5, 6, 7]), 4), h.case(t([1, 2, None, 3, None, 4]), 2),
             h.case(t([0, 100000, 5, None, None, 6, 7]), 100000), h.case(t([1, None, 2, None, 3, None, 4]), 4)]
    for i in range(30):
        n = rng.randint(1, 12)
        vals = h.distinct(rng, n, 0, 100000)
        tests.append(h.case(h.random_tree(rng, n, values=vals), rng.choice(vals)))
    for shape in ("left", "right", "zigzag", "complete"):
        n = rng.randint(20, 80)
        vals = h.distinct(rng, n, 0, 100000)
        tests.append(h.case(h.random_tree(rng, n, shape=shape, values=vals), rng.choice(vals)))
    for _ in range(10):
        n = rng.randint(80, 2000)
        vals = h.distinct(rng, n, 0, 100000)
        tests.append(h.case(h.random_tree(rng, n, values=vals), rng.choice(vals)))
    vals = h.distinct(rng, 10000, 0, 100000)
    tests.append(h.stress(h.case(h.random_tree(rng, 10000, values=vals), vals[-1])))
    vals = h.distinct(rng, 10000, 0, 100000)
    tests.append(h.stress(h.case(h.random_tree(rng, 10000, shape="complete", values=vals), vals[-1])))
    vals = h.distinct(rng, 5000, 0, 100000)
    tests.append(h.stress(h.case(h.random_tree(rng, 5000, shape="zigzag", values=vals), vals[2500])))
    vals = h.distinct(rng, 5000, 0, 100000)
    tests.append(h.stress(h.case(h.random_tree(rng, 5000, shape="left", values=vals), vals[-1])))
    return tests
