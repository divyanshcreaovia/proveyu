def generate(rng, h):
    M = h.INT_MAX
    tests = [h.case([M]), h.case([0, 0]), h.case([M, M]), h.case([1 << 30, (1 << 30) - 1]), h.case([1 << 30, 1 << 29]),
             h.case([5, 5, 5, 5]), h.case([1, 2, 4, 8, 16]), h.case([7, 6, 5, 4]), h.case([M, 1 << 30, 12345]),
             h.case([0, M - 1, 1])]
    for _ in range(25):
        tests.append(h.case(h.ints(rng, rng.randint(1, 10), 0, 63)))
    for _ in range(15):
        tests.append(h.case(h.ints(rng, rng.randint(1, 10), 0, M)))
    for _ in range(8):
        tests.append(h.case(h.ints(rng, rng.randint(50, 400), 0, M)))
    # O(n^2) pairs is too slow here (values below 2^20 keep the largest input under the data budget)
    tests.append(h.stress(h.case(h.ints(rng, 70000, 0, (1 << 20) - 1))))
    tests.append(h.stress(h.case(h.ints(rng, 50000, 0, M))))
    tests.append(h.stress(h.case(h.ints(rng, 50000, 1 << 30, M))))
    return tests
