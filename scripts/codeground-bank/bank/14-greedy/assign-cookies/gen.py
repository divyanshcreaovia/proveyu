def generate(rng, h):
    M = h.INT_MAX
    tests = [
        h.case([1], [1]), h.case([2], [1]), h.case([1], [2]), h.case([1, 2, 3], [1, 1]), h.case([1, 2], [1, 2, 3]),
        h.case([5, 5, 5], [5, 5, 5]), h.case([5, 5, 5], [4, 4, 4, 4]), h.case([10, 9, 8, 7], [5, 6, 7, 8]),
        h.case([M, M], [M]), h.case([M, 1], [M - 1, 1]), h.case([1, 1, 1, 1], [M]), h.case([3, 1, 2], [3, 2, 1]),
        h.case([7], [1, 2, 3, 4, 5, 6]), h.case([1, 2, 3, 4, 5, 6], [7]),
    ]
    for _ in range(40):
        n, m = rng.randint(1, 10), rng.randint(1, 10)
        hi = rng.choice([5, 10, 100])
        tests.append(h.case(h.ints(rng, n, 1, hi), h.ints(rng, m, 1, hi)))
    for _ in range(10):
        n, m = rng.randint(100, 3000), rng.randint(100, 3000)
        hi = rng.choice([1000, 10**6, M])
        tests.append(h.case(h.ints(rng, n, 1, hi), h.ints(rng, m, 1, hi)))
    N = 3 * 10**4
    tests.append(h.stress(h.case(h.ints(rng, N, 1, 10**5), h.ints(rng, N, 1, 10**5))))
    tests.append(h.stress(h.case(list(range(N, 0, -1)), list(range(1, N + 1)))))
    tests.append(h.stress(h.case(h.ints(rng, N, 2, 9), h.ints(rng, N, 1, 8))))
    return tests
