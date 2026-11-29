def generate(rng, h):
    B = 10 ** 9
    tests = [h.case([1]), h.case([B, -B]), h.case([-B, B]), h.case([2, 1]), h.case([1, 1]), h.case([5, 4, 3, 2, 1]),
             h.case([1, 2, 3, 4, 5]), h.case([3, 3, 3, 3]), h.case([3, 1, 2, 3, 1]), h.case([B, B, -B, -B]),
             h.case([0, -1, 1, -2, 2]), h.case([2, 1, 2, 1, 2, 1])]
    for _ in range(36):
        n = rng.randint(1, 12)
        tests.append(h.case(h.ints(rng, n, -rng.choice([3, 20, B]), rng.choice([3, 20, B]))))
    for _ in range(10):
        n = rng.randint(100, 1000)
        tests.append(h.case(h.ints(rng, n, -B, B) if rng.random() < 0.5 else h.ints(rng, n, -50, 50)))
    n = 10 ** 5
    tests.append(h.stress(h.case(sorted(h.ints(rng, n, -999, 999), reverse=True))))
    tests.append(h.stress(h.case(h.ints(rng, n, -999, 999))))
    tests.append(h.stress(h.case(list(range(n // 2, 0, -1)))))
    return tests
