def generate(rng, h):
    tests = [h.case([[5]]), h.case([[100]]), h.case([[-100]]), h.case([[1, 2], [3, 4]]), h.case([[-100, -100], [-100, -100]]),
             h.case([[100] * 3] * 3), h.case([[2, 1, 3], [6, 5, 4], [7, 8, 9]]), h.case([[-19, 57], [-40, -5]]),
             h.case([[1, 100, 100], [100, 100, 1], [1, 100, 100]]), h.case([[0] * 4] * 4),
             h.case([[100, 100, -100], [100, -100, 100], [-100, 100, 100]]),
             h.case([[i * 4 + j for j in range(4)] for i in range(4)])]
    # small random
    for _ in range(30):
        n = rng.randint(2, 7)
        tests.append(h.case(h.matrix(rng, n, n, -100, 100)))
    # medium random
    for _ in range(10):
        n = rng.randint(8, 60)
        tests.append(h.case(h.matrix(rng, n, n, -100, 100)))
    # the largest grids: trying every path (3^n of them) never finishes
    tests.append(h.stress(h.case(h.matrix(rng, 100, 100, -100, 100))))
    tests.append(h.stress(h.case([[-100] * 100 for _ in range(100)])))
    tests.append(h.stress(h.case(h.matrix(rng, 100, 100, 0, 100))))
    tests.append(h.stress(h.case([[100 if (i + j) % 2 else -100 for j in range(100)] for i in range(100)])))
    return tests
