def generate(rng, h):
    # n is the only input, so 1..11 are all the tests there are
    return [h.case(n) if n <= 8 else h.stress(h.case(n)) for n in range(1, 12)]
