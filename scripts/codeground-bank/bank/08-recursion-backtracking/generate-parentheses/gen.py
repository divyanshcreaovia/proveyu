def generate(rng, h):
    # n is the only input and 1 <= n <= 8, so every possible input is a test
    tests = [h.case(n) for n in range(1, 7)]
    for n in (7, 8):
        tests.append(h.stress(h.case(n)))
    return tests
