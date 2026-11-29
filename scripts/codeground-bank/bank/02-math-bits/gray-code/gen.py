def generate(rng, h):
    # n has only 14 possible values: every one of them is a test
    tests = [h.case(n) for n in range(1, 14)]
    tests.append(h.stress(h.case(14)))
    return tests
