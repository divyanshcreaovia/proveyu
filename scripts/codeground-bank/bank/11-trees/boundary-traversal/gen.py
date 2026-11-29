def generate(rng, h):
    t = h.tree
    tests = [h.case(t([1])), h.case(t([1, 2])), h.case(t([1, None, 2])), h.case(t([1, 2, 3])),
             h.case(t([1, None, 2, 3, 4])), h.case(t([1, 2, 3, 4, 5, 6, None, None, None, 7, 8, 9, 10])),
             h.case(t([1, 2, None, None, 3, 4])), h.case(t([1, None, 2, 3, None, None, 4])),
             h.case(t([20, 8, 22, 4, 12, None, 25, None, None, 10, 14])), h.case(t([-100, 100, -100, None, 0, 0])),
             h.case(t([5, 5, 5, 5, 5, 5, 5]))]
    for n in range(3, 13):
        tests.append(h.case(h.random_tree(rng, n, -100, 100)))
    for _ in range(22):
        tests.append(h.case(h.random_tree(rng, rng.randint(2, 12), -100, 100)))
    for shape in ("left", "right", "zigzag", "complete"):
        tests.append(h.case(h.random_tree(rng, rng.randint(10, 40), -100, 100, shape=shape)))
    for _ in range(10):
        tests.append(h.case(h.random_tree(rng, rng.randint(40, 3000), -100, 100)))
    tests.append(h.stress(h.case(h.random_tree(rng, 10000, -100, 100))))
    tests.append(h.stress(h.case(h.random_tree(rng, 10000, -100, 100, shape="complete"))))
    tests.append(h.stress(h.case(h.random_tree(rng, 5000, -100, 100, shape="zigzag"))))
    tests.append(h.stress(h.case(h.random_tree(rng, 5000, -100, 100, shape="left"))))
    return tests
