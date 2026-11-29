def generate(rng, h):
    M = 5 * 10**4
    tests = [h.case([2, 1]), h.case([1, 2]), h.case([7, 7, 7, 7, 7]), h.case([M, -M]), h.case([-M, M, 0, -M, M]),
             h.case([1, 2, 3, 4, 5, 6]), h.case([-1, -2, -3, -4]), h.case([3, 1, 2, 3, 1, 2]), h.case([0]),
             h.case([M]), h.case([-M])]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, -20, 20)))
    for _ in range(10):
        n = rng.randint(100, 3000)
        tests.append(h.case(h.ints(rng, n, -M, M)))
    n = M
    tests.append(h.stress(h.case(h.ints(rng, n, -M, M))))
    tests.append(h.stress(h.case(list(range(M, M - n, -1)))))        # reverse sorted
    tests.append(h.stress(h.case(h.ints(rng, n, -3, 3))))            # many duplicates
    return tests
