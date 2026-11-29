def generate(rng, h):
    # n is the only input and 1 <= n <= 15, so every possible input is a test
    tests = [h.case(n) for n in range(1, 13)]
    for n in (13, 14, 15):
        tests.append(h.stress(h.case(n)))
    return tests
