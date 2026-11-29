def generate(rng, h):
    # n <= 30: every possible input is a test
    tests = [h.case(n) for n in range(0, 31) if n not in (28, 29)]
    tests.append(h.stress(h.case(29)))
    tests.append(h.stress(h.case(28)))
    return tests
