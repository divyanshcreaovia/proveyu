def generate(rng, h):
    L = h.lst
    tests = [h.case(L([-100, -100])), h.case(L([100])), h.case(L([1, 1, 1, 2])), h.case(L([1, 2, 2, 2])),
             h.case(L([1, 2, 3, 3, 4, 4, 5])), h.case(L([1, 1, 2, 2])), h.case(L([-100, 0, 0, 100])), h.case(L([1, 2, 3, 4, 5]))]
    for _ in range(30):
        tests.append(h.case(L(h.sorted_ints(rng, rng.randint(1, 12), -6, 6))))
    for _ in range(10):
        tests.append(h.case(L(h.sorted_ints(rng, rng.randint(13, 300), -100, 100))))
    tests.append(h.stress(h.case(L(h.sorted_ints(rng, 300, -100, 100)))))
    tests.append(h.stress(h.case(L([5] * 300))))
    tests.append(h.stress(h.case(L(sorted(list(range(-100, 101)) + list(range(-100, 101, 2))[:99])))))
    return tests
