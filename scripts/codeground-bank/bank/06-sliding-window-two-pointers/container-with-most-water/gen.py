def generate(rng, h):
    M = 10 ** 4
    N = 10 ** 5
    tests = [h.case([0, 0]), h.case([M, M]), h.case([1, 8, 6, 2, 5, 4, 8, 3, 7]), h.case([1, 1]), h.case([4, 3, 2, 1, 4]),
             h.case([1, 2, 1]), h.case([1, 2, 3, 4, 5, 6]), h.case([6, 5, 4, 3, 2, 1]), h.case([0, M, M, 0]),
             h.case([M, 0, 0, 0, 0, M]), h.case([2, 3, 10, 5, 7, 8, 9]), h.case([5, 5, 5, 5, 5]), h.case([0, 0, 0, 7])]
    for _ in range(30):
        n = rng.randint(2, 10)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([10, 100, M]))))
    for _ in range(10):
        n = rng.randint(100, 800)
        tests.append(h.case(h.ints(rng, n, 0, M)))
    tests.append(h.stress(h.case(h.ints(rng, N, 0, M))))
    tests.append(h.stress(h.case([M] * N)))
    tests.append(h.stress(h.case([i * M // N for i in range(N)])))
    tests.append(h.stress(h.case([0] * (N - 2) + [1, 1])))
    return tests
