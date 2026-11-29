def generate(rng, h):
    M = 10**5
    tests = [h.case([1]), h.case([M]), h.case([3, 3, 3]), h.case([1, 2, 3, 4, 5]), h.case([5, 4, 3, 2, 1]),
             h.case([100, 80, 60, 70, 60, 75, 85]), h.case([M, 1, M]), h.case([1, M, 1, M]), h.case([2, 1, 2, 1, 2])]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 1, rng.choice([3, 20, M]))))
    for _ in range(8):
        n = rng.randint(50, 2000)
        tests.append(h.case(h.ints(rng, n, 1, rng.choice([10, 1000, M]))))
    tests.append(h.case(sorted(h.ints(rng, 2000, 1, M))))
    tests.append(h.case(sorted(h.ints(rng, 2000, 1, M), reverse=True)))
    n = 10**5
    tests.append(h.stress(h.case(sorted(h.ints(rng, n, 1, 9)))))        # non-decreasing: a naive scan goes back to day 0
    tests.append(h.stress(h.case(h.ints(rng, n, 1, 99))))
    tests.append(h.stress(h.case([M] + [rng.randint(1, 9) if i % 2 else 9 + i * 90 // n for i in range(n - 1)])))
    return tests
