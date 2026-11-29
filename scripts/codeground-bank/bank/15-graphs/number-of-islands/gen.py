def words(g):
    return ["".join(str(x) for x in row) for row in g]


def snake(r, c):
    g = [[0] * c for _ in range(r)]
    for i in range(r):
        if i % 2 == 0:
            g[i] = [1] * c
        else:
            g[i][c - 1 if i % 4 == 1 else 0] = 1
    return g


def generate(rng, h):
    tests = [h.case(["0"]), h.case(["1"]), h.case(["00", "00"]), h.case(["11", "11"]), h.case(["10101"]),
             h.case(["1", "0", "1", "1", "0", "1"]), h.case(["010", "111", "010"]), h.case(["1001", "0000", "1001"]),
             h.case(words(snake(5, 7)))]
    for _ in range(26):
        r, c = rng.randint(1, 8), rng.randint(1, 8)
        tests.append(h.case(words(h.grid(rng, r, c, rng.choice([0.3, 0.5, 0.7])))))
    for _ in range(12):
        r, c = rng.randint(10, 40), rng.randint(10, 40)
        tests.append(h.case(words(h.grid(rng, r, c, rng.choice([0.4, 0.55, 0.7])))))
    tests.append(h.case(words([[(i + j) % 2 for j in range(40)] for i in range(40)])))
    tests.append(h.stress(h.case(words([[1] * 300 for _ in range(300)]))))
    tests.append(h.stress(h.case(words(snake(300, 300)))))
    tests.append(h.stress(h.case(words([[(i + j) % 2 for j in range(300)] for i in range(300)]))))
    tests.append(h.stress(h.case(words(h.grid(rng, 300, 300, 0.6)))))
    return tests
