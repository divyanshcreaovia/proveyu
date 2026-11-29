def generate(rng, h):
    t = h.tree
    ex = t([3, 5, 1, 6, 2, 0, 8, None, None, 7, 4])
    tests = [h.case(t([1]), 1, 0), h.case(t([1]), 1, 3), h.case(t([1, 2]), 2, 1), h.case(ex, 5, 2), h.case(ex, 5, 0),
             h.case(ex, 7, 4), h.case(ex, 7, 5), h.case(ex, 3, 3), h.case(ex, 4, 1000), h.case(t([0, None, 3000, 1500]), 1500, 2)]
    for i in range(30):
        n = rng.randint(1, 12)
        vals = h.distinct(rng, n, 0, 3000)
        tests.append(h.case(h.random_tree(rng, n, values=vals), rng.choice(vals), rng.randint(0, 6 if i % 6 else 1000)))
    for shape in ("left", "right", "zigzag", "complete"):
        n = rng.randint(20, 80)
        vals = h.distinct(rng, n, 0, 3000)
        tests.append(h.case(h.random_tree(rng, n, shape=shape, values=vals), rng.choice(vals), rng.randint(0, 20)))
    for _ in range(10):
        n = rng.randint(80, 500)
        vals = h.distinct(rng, n, 0, 3000)
        tests.append(h.case(h.random_tree(rng, n, values=vals), rng.choice(vals), rng.randint(1, 15)))
    vals = h.distinct(rng, 500, 0, 3000)
    tests.append(h.stress(h.case(h.random_tree(rng, 500, values=vals), vals[-1], 6)))
    vals = h.distinct(rng, 500, 0, 3000)
    tests.append(h.stress(h.case(h.random_tree(rng, 500, shape="complete", values=vals), vals[-1], 8)))
    vals = h.distinct(rng, 500, 0, 3000)
    tests.append(h.stress(h.case(h.random_tree(rng, 500, shape="zigzag", values=vals), vals[250], 249)))
    return tests
