def generate(rng, h):
    L = h.lst
    tests = [h.case(L([-5000])), h.case(L([5000, -5000])), h.case(L([0, 0, 0, 0])), h.case(L(list(range(1, 21)))),
             h.case(L([1, 2, 1])), h.case(L([-1, -2, -3, -4]))]
    for n in range(1, 25):
        tests.append(h.case(L(h.ints(rng, n, -50, 50))))
    for _ in range(20):
        tests.append(h.case(L(h.ints(rng, rng.randint(25, 1000), -5000, 5000))))
    tests.append(h.stress(h.case(L(h.ints(rng, 5000, -5000, 5000)))))
    tests.append(h.stress(h.case(L(list(range(-2500, 2500))))))
    return tests
