def generate(rng, h):
    L = h.lst
    tests = [h.case(L([]), 100), h.case(L([1]), 1), h.case(L([1]), 2), h.case(L([1, 4, 3, 2, 5, 2]), 3), h.case(L([2, 1]), 2),
             h.case(L([-100, 100]), -100), h.case(L([100, -100]), 100), h.case(L([3, 3, 3]), 3), h.case(L([5, 4, 3, 2, 1]), 3)]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(L(h.ints(rng, n, -10, 10)), rng.randint(-12, 12)))
    for _ in range(10):
        tests.append(h.case(L(h.ints(rng, rng.randint(11, 200), -100, 100)), rng.randint(-100, 100)))
    tests.append(h.stress(h.case(L(h.ints(rng, 200, -100, 100)), 0)))
    tests.append(h.stress(h.case(L([100 - (i % 2) * 200 for i in range(200)]), 0)))
    return tests
