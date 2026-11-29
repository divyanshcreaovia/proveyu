def generate(rng, h):
    M = 10 ** 4
    tests = [h.case([1]), h.case([1, 1]), h.case([1, 1, 1]), h.case([-M, -M, -M, M, M, M]), h.case([1, 2, 3]),
             h.case([0, 0, 1, 1, 1, 1, 2, 3, 3]), h.case([1, 1, 1, 2, 2, 3]), h.case([5, 5, 5, 5, 5, 5, 5]),
             h.case([-2, -2, -2, -1, 0, 0, 0]), h.case([1, 2, 2, 2])]
    for _ in range(36):
        n = rng.randint(1, 12)
        tests.append(h.case(sorted(h.ints(rng, n, -rng.choice([2, 5, M]), rng.choice([2, 5, M])))))
    for _ in range(10):
        n = rng.randint(50, 3000)
        k = rng.choice([3, 50, 1000, M])
        tests.append(h.case(sorted(h.ints(rng, n, -k, k))))
    n = 3 * 10 ** 4
    tests.append(h.stress(h.case([-M] * n)))
    tests.append(h.stress(h.case(sorted(h.ints(rng, n, -M, M)))))
    tests.append(h.stress(h.case(sorted(list(range(-M, -M + n // 3)) * 3))))
    return tests
