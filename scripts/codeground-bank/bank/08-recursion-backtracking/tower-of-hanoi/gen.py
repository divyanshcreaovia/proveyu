def generate(rng, h):
    # n is the only input and 1 <= n <= 10, so every possible input is a test
    tests = [h.case(n) for n in range(1, 9)]
    for n in (9, 10):
        tests.append(h.stress(h.case(n)))
    return tests
