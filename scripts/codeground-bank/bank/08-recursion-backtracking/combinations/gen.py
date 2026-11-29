def generate(rng, h):
    tests = []
    for n in range(1, 13):
        for k in range(1, n + 1):
            if n == 12 and k in (5, 6, 7):
                tests.append(h.stress(h.case(n, k)))   # the most combinations: C(12, 6) = 924
            else:
                tests.append(h.case(n, k))
    return tests
