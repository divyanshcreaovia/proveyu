def generate(rng, h):
    t = h.tree
    tests = [h.case(t([1])), h.case(t([1, 2])), h.case(t([1, None, 2])), h.case(t([4, 2, 7, 1, 3, 6, 9])),
             h.case(t([-100, 100, None, -1])), h.case(t([0, 0, 0, 0, None, None, 0]))]
    for n in range(2, 12):
        tests.append(h.case(h.random_tree(rng, n, -100, 100)))
    for shape in ("left", "right", "zigzag", "complete"):
        tests.append(h.case(h.random_tree(rng, 30, -100, 100, shape=shape)))
    for _ in range(20):
        tests.append(h.case(h.random_tree(rng, rng.randint(12, 100), -100, 100)))
    for shape in ("random", "complete", "left"):
        tests.append(h.stress(h.case(h.random_tree(rng, 100, -100, 100, shape=shape))))
    return tests
