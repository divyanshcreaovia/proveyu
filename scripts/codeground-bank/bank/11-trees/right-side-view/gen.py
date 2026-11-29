def generate(rng, h):
    t = h.tree
    tests = [h.case(t([1])), h.case(t([1, 2])), h.case(t([1, None, 2])), h.case(t([1, 2, 3, None, 5, None, 4])),
             h.case(t([1, 2, 3, 4])), h.case(t([1, 2, 3, 4, None, None, None, 5])), h.case(t([1, 2, 3, None, 5, 6])),
             h.case(t([-100, 100, -100, 0, None, None, None, 100])), h.case(t([7, 7, 7, 7, 7, 7, 7]))]
    for n in range(3, 13):
        tests.append(h.case(h.random_tree(rng, n, -100, 100)))
    for _ in range(22):
        tests.append(h.case(h.random_tree(rng, rng.randint(2, 12), -100, 100)))
    for shape in ("left", "right", "zigzag", "complete"):
        tests.append(h.case(h.random_tree(rng, rng.randint(10, 60), -100, 100, shape=shape)))
    for _ in range(12):
        tests.append(h.case(h.random_tree(rng, rng.randint(13, 100), -100, 100)))
    for shape in ("random", "complete", "left", "zigzag"):
        tests.append(h.stress(h.case(h.random_tree(rng, 100, -100, 100, shape=shape))))
    return tests
