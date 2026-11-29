def generate(rng, h):
    # every n from 1 to 30 (the whole input space)
    tests = [h.case(n) for n in range(1, 30)]
    tests.append(h.stress(h.case(30)))
    return tests
