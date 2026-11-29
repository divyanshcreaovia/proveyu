def tri(rng, n, lo, hi):
    return [h_ints(rng, i + 1, lo, hi) for i in range(n)]


def h_ints(rng, n, lo, hi):
    return [rng.randint(lo, hi) for _ in range(n)]


def generate(rng, h):
    M = 10 ** 4
    tests = [h.case([[0]]), h.case([[M]]), h.case([[-M]]), h.case([[1], [2, 3]]), h.case([[1], [3, 2]]),
             h.case([[2], [3, 4], [6, 5, 7], [4, 1, 8, 3]]), h.case([[-1], [2, 3], [1, -1, -3]]),
             h.case([[5]] + [[5] * (i + 1) for i in range(1, 10)]),
             h.case([[M] * (i + 1) for i in range(200)]), h.case([[-M] * (i + 1) for i in range(200)]),
             # greedy (always the smaller child) goes wrong here
             h.case([[1], [2, 1], [1, 9, 9], [1, 9, 9, 9]]),
             h.case([[0], [M, -M], [-M, M, M], [-M, M, M, M]])]
    for _ in range(30):
        n = rng.randint(1, 12)
        tests.append(h.case(tri(rng, n, -rng.choice([10, 100, M]), rng.choice([10, 100, M]))))
    for _ in range(8):
        n = rng.randint(20, 120)
        tests.append(h.case(tri(rng, n, -M, M)))
    # 200 rows: the plain recursion visits 2^199 paths
    tests.append(h.stress(h.case(tri(rng, 200, -M, M))))
    tests.append(h.stress(h.case(tri(rng, 200, 0, M))))
    tests.append(h.stress(h.case([[(i * 7 + j * 13) % 21 - 10 for j in range(i + 1)] for i in range(200)])))
    return tests
