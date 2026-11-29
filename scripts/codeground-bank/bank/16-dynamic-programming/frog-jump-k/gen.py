def generate(rng, h):
    tests = [h.case([0], 1), h.case([10000], 100), h.case([0, 10000], 1), h.case([10000, 0], 100), h.case([5, 5, 5, 5], 2),
             h.case([10, 30, 40, 50, 20], 3), h.case([10, 20, 10], 1), h.case([10, 20, 10], 2), h.case([1, 9, 9, 9, 1], 3),
             h.case([1, 9, 9, 9, 1], 4), h.case([0, 10000] * 5, 2), h.case([3, 1, 4, 1, 5, 9, 2, 6], 100),
             h.case(list(range(10)), 9)]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([10, 100, 10000])), rng.randint(1, min(100, n + 2))))
    for _ in range(8):
        n = rng.randint(50, 2000)
        tests.append(h.case(h.ints(rng, n, 0, 10000), rng.randint(1, 100)))
    n = 10 ** 4
    tests.append(h.stress(h.case(h.ints(rng, n, 0, 10000), 100)))
    tests.append(h.stress(h.case([0 if i % 100 == 0 else 10000 for i in range(n)], 100)))
    tests.append(h.stress(h.case([rng.randint(0, 50) + (i % 2) * 9000 for i in range(n)], 99)))
    return tests
