def generate(rng, h):
    M = h.INT_MAX
    tests = [h.case([0]), h.case([M]), h.case([M, M]), h.case([0, 0, 0]), h.case([0, M, 0, M]), h.case([1, 2, 4, 8]),
             h.case([1431655765, 715827882]), h.case([1 << 30, 0]), h.case([3, 5, 6]), h.case([M, 0, 1 << 30, 12345])]
    for _ in range(25):
        tests.append(h.case(h.ints(rng, rng.randint(1, 10), 0, 63)))
    for _ in range(15):
        tests.append(h.case(h.ints(rng, rng.randint(1, 10), 0, M)))
    for _ in range(8):
        tests.append(h.case(h.ints(rng, rng.randint(50, 400), 0, M)))
    # half the numbers 0 and half 2^31 - 1: every bit gives (n/2)^2, the largest total
    half = [0] * 25000 + [M] * 25000
    rng.shuffle(half)
    tests.append(h.stress(h.case(half)))
    tests.append(h.stress(h.case(h.ints(rng, 50000, 0, M))))
    tests.append(h.stress(h.case(h.ints(rng, 50000, 1 << 30, M))))
    return tests
