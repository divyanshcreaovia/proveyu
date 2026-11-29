def generate(rng, h):
    tests = [h.case([[0]]), h.case([[1]]), h.case([[1, 1], [1, 0]]), h.case([[1, 1], [1, 1]]), h.case([[0, 0], [0, 0]]),
             h.case([[1] * 300]), h.case([[1]] * 300), h.case([[0] * 300]),
             h.case([[1, 0, 1, 0, 0], [1, 0, 1, 1, 1], [1, 1, 1, 1, 1], [1, 0, 0, 1, 0]]),
             h.case([[1] * 6 for _ in range(6)]), h.case([[1] * 7 for _ in range(4)]),
             h.case([[1 if (i + j) % 2 == 0 else 0 for j in range(8)] for i in range(8)]),
             h.case([[0 if i == j else 1 for j in range(9)] for i in range(9)])]
    for _ in range(30):
        r, c = rng.randint(1, 8), rng.randint(1, 8)
        tests.append(h.case(h.grid(rng, r, c, rng.choice([0.3, 0.6, 0.8, 0.95]))))
    for _ in range(10):
        r, c = rng.randint(10, 30), rng.randint(10, 30)
        tests.append(h.case(h.grid(rng, r, c, rng.choice([0.7, 0.9, 0.97]))))
    # 300 x 300: checking every square at every corner is far too slow on mostly-1 matrices
    n = 300
    tests.append(h.stress(h.case([[1] * n for _ in range(n)])))
    tests.append(h.stress(h.case(h.grid(rng, n, n, 0.995))))
    almost = [[1] * n for _ in range(n)]
    for i in range(n):
        almost[i][(i * 7) % n] = 0
    tests.append(h.stress(h.case(almost)))
    tests.append(h.stress(h.case(h.grid(rng, n, n, 0.5))))
    return tests
