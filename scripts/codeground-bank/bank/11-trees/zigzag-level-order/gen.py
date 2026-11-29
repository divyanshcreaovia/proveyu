def generate(rng, h):
    t = h.tree
    tests = [h.case(t([])), h.case(t([1])), h.case(t([1, 2])), h.case(t([1, None, 2])), h.case(t([3, 9, 20, None, None, 15, 7])),
             h.case(t([1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15])), h.case(t([1, 2, 3, 4, None, None, 5])),
             h.case(t([-100, 100, -100, None, 100, -100])), h.case(t([0, 0, 0, 0, 0]))]
    for n in range(3, 13):
        tests.append(h.case(h.random_tree(rng, n, -100, 100)))
    for _ in range(20):
        tests.append(h.case(h.random_tree(rng, rng.randint(2, 12), -100, 100)))
    for shape in ("left", "right", "zigzag", "complete"):
        tests.append(h.case(h.random_tree(rng, rng.randint(10, 40), -100, 100, shape=shape)))
    for _ in range(10):
        tests.append(h.case(h.random_tree(rng, rng.randint(40, 1500), -100, 100)))
    tests.append(h.stress(h.case(h.random_tree(rng, 2000, -100, 100))))
    tests.append(h.stress(h.case(h.random_tree(rng, 2000, -100, 100, shape="complete"))))
    tests.append(h.stress(h.case(h.random_tree(rng, 2000, -100, 100, shape="zigzag"))))
    return tests
