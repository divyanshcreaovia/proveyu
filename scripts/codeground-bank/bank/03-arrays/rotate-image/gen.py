def generate(rng, h):
    tests = [h.case([[5]]), h.case([[-1000]]), h.case([[1, 2], [3, 4]]), h.case([[1, 2, 3], [4, 5, 6], [7, 8, 9]]),
             h.case([[0, 0], [0, 0]]), h.case([[1000, -1000], [-1000, 1000]]), h.case([[7, 7, 7], [7, 7, 7], [7, 7, 7]]),
             h.case([[i * 4 + j for j in range(4)] for i in range(4)])]
    for _ in range(36):
        n = rng.randint(1, 7)
        tests.append(h.case(h.matrix(rng, n, n, -rng.choice([9, 1000]), rng.choice([9, 1000]))))
    for _ in range(10):
        n = rng.randint(8, 80)
        tests.append(h.case(h.matrix(rng, n, n, -1000, 1000)))
    tests.append(h.stress(h.case(h.matrix(rng, 200, 200, -1000, 1000))))
    tests.append(h.stress(h.case(h.matrix(rng, 199, 199, -1000, 1000))))
    tests.append(h.stress(h.case([[i * 5 + j % 5 for j in range(200)] for i in range(200)])))
    return tests
