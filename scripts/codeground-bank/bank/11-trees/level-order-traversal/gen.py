def generate(rng, h):
    t = h.tree
    V = 1000
    tests = [h.case(t([])), h.case(t([1])), h.case(t([1, 2])), h.case(t([1, None, 2])), h.case(t([-V, V, -V])),
             h.case(t([1, 2, 3, 4, 5, 6, 7])), h.case(t([1, 2, None, 3, None, 4])), h.case(t([1, None, 2, None, 3, None, 4])),
             h.case(t([5, 5, 5, None, 5, 5])), h.case(t([1, 2, 3, None, 4, 5, None, None, 6, 7]))]
    for n in range(2, 14):
        tests.append(h.case(h.random_tree(rng, n, -V, V)))
    for _ in range(12):
        tests.append(h.case(h.random_tree(rng, rng.randint(1, 10), -V, V)))
    for shape in ("left", "right", "zigzag", "complete"):
        tests.append(h.case(h.random_tree(rng, rng.randint(20, 60), -V, V, shape=shape)))
    for _ in range(15):
        tests.append(h.case(h.random_tree(rng, rng.randint(50, 2000), -V, V)))
    tests.append(h.stress(h.case(h.random_tree(rng, 10**4, -V, V))))
    tests.append(h.stress(h.case(h.random_tree(rng, 10**4, -V, V, shape="complete"))))
    tests.append(h.stress(h.case(h.random_tree(rng, 5000, -V, V, shape="left"))))
    tests.append(h.stress(h.case(h.random_tree(rng, 5000, -V, V, shape="zigzag"))))
    return tests
