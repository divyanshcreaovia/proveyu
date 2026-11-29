def generate(rng, h):
    t = h.tree
    tests = [h.case(t([])), h.case(t([7])), h.case(t([1, 2])), h.case(t([1, None, 2])), h.case(t([-100, 100, -100])),
             h.case(t([1, 2, 3, None, None, None, 4, 5])), h.case(t([0, 0, 0, 0, 0, 0, 0, 0]))]
    for n in range(2, 14):
        tests.append(h.case(h.random_tree(rng, n, -100, 100)))
    for _ in range(12):
        tests.append(h.case(h.random_tree(rng, rng.randint(1, 10), -100, 100)))
    for shape in ("left", "right", "zigzag", "complete"):
        tests.append(h.case(h.random_tree(rng, rng.randint(20, 60), -100, 100, shape=shape)))
    for _ in range(15):
        tests.append(h.case(h.random_tree(rng, rng.randint(50, 2000), -100, 100)))
    tests.append(h.stress(h.case(h.random_tree(rng, 10**4, -100, 100))))
    tests.append(h.stress(h.case(h.random_tree(rng, 10**4, -100, 100, shape="complete"))))
    tests.append(h.stress(h.case(h.random_tree(rng, 5000, -100, 100, shape="zigzag"))))
    return tests
