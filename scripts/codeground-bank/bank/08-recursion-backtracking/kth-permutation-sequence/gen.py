def generate(rng, h):
    fact = [1, 1, 2, 6, 24, 120, 720, 5040, 40320, 362880]
    tests = [h.case(1, 1), h.case(2, 2), h.case(3, 1), h.case(3, 6), h.case(3, 3), h.case(4, 1), h.case(4, 24),
             h.case(9, 1), h.case(9, 2), h.case(8, 40320), h.case(9, 40321), h.case(6, 720), h.case(5, 120)]
    for _ in range(26):
        n = rng.randint(2, 7)
        tests.append(h.case(n, rng.randint(1, fact[n])))
    for _ in range(14):
        n = rng.randint(8, 9)
        tests.append(h.case(n, rng.randint(1, fact[n])))
    tests.append(h.stress(h.case(9, 362880)))
    tests.append(h.stress(h.case(9, 362879)))
    tests.append(h.stress(h.case(9, 300000)))
    return tests
