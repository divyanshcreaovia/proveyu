def generate(rng, h):
    # n <= 20: every possible input is a test
    tests = [h.case(n) for n in range(0, 21) if n not in (17, 18)]
    tests.append(h.stress(h.case(18)))
    tests.append(h.stress(h.case(17)))
    return tests
