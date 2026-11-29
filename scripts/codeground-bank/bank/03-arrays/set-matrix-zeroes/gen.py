def rand_matrix(rng, h, r, c, lo, hi, p_zero):
    return [[0 if rng.random() < p_zero else rng.randint(lo, hi) for _ in range(c)] for _ in range(r)]


def generate(rng, h):
    B = 10 ** 9
    tests = [h.case([[0]]), h.case([[5]]), h.case([[0, 1]]), h.case([[1], [0]]), h.case([[0, 0], [0, 0]]),
             h.case([[1, 2], [3, 4]]), h.case([[0, 1, 2], [3, 4, 5], [6, 7, 8]]), h.case([[1, 2, 3], [4, 5, 6], [7, 8, 0]]),
             h.case([[1, 0, 3], [4, 5, 6]]), h.case([[1, 2], [0, 4], [5, 6]]), h.case([[-B, B], [B, 0]]),
             h.case([[B, -B, B]]), h.case([[0, 0, 0, 5], [3, 4, 5, 2], [1, 3, 1, 5]]),
             h.case([[1, 1, 1], [1, 0, 1], [1, 1, 1]])]
    for _ in range(36):
        r, c = rng.randint(1, 6), rng.randint(1, 6)
        lo, hi = rng.choice([(-9, 9), (0, 3), (-B, B)])
        tests.append(h.case(rand_matrix(rng, h, r, c, lo, hi, rng.choice([0.0, 0.05, 0.15, 0.3]))))
    for _ in range(8):
        r, c = rng.randint(10, 80), rng.randint(10, 80)
        tests.append(h.case(rand_matrix(rng, h, r, c, -B, B, rng.choice([0.0, 0.002, 0.01, 0.05]))))
    m = rand_matrix(rng, h, 200, 200, 1, 999, 0.0)
    m[0][0] = 0
    tests.append(h.stress(h.case(m)))
    tests.append(h.stress(h.case(rand_matrix(rng, h, 200, 200, -999, 999, 0.0005))))
    m = rand_matrix(rng, h, 200, 200, -999, 999, 0.0)
    m[199][57] = 0
    m[123][199] = 0
    tests.append(h.stress(h.case(m)))
    return tests
