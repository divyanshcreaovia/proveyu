def generate(rng, h):
    t = h.tree
    tests = [h.case(t([1])), h.case(t([-100])), h.case(t([1, 2])), h.case(t([1, None, 2])), h.case(t([1, 2, 3])),
             h.case(t([1, 2, 3, None, 5])), h.case(t([-1, -2, -3, -4, None, None, -5])), h.case(t([0, 0, 0, 0, 0, 0, 0])),
             h.case(t([100, -100, None, 100, None, -100])), h.case(t([1, 2, 3, 4, 5, 6, 7, None, None, 8]))]
    for n in range(2, 14):
        tests.append(h.case(h.random_tree(rng, n, -100, 100)))
    for _ in range(14):
        tests.append(h.case(h.random_tree(rng, rng.randint(1, 10), -100, 100)))
    for shape in ("left", "right", "zigzag", "complete"):
        tests.append(h.case(h.random_tree(rng, rng.randint(20, 60), -100, 100, shape=shape)))
    for _ in range(10):
        tests.append(h.case(h.random_tree(rng, rng.randint(30, 100), -100, 100)))
    tests.append(h.stress(h.case(h.random_tree(rng, 100, -100, 100))))
    tests.append(h.stress(h.case(h.random_tree(rng, 100, -100, 100, shape="complete"))))
    # many long paths: a right spine of 50 nodes, each but the last with a leaf on its left (99 nodes, 50 paths)
    lv = [-100]
    for i in range(49):
        lv += [rng.randint(-100, 100), -100]
        if i < 48:
            lv += [None, None]
    tests.append(h.stress(h.case(t(lv))))
    return tests
