LIM = 10**9


def young(rng, r, c, start, d):
    """rows and columns sorted (non-decreasing); steps of 0..d, values stay within [-10^9, 10^9]"""
    m = [[0] * c for _ in range(r)]
    for i in range(r):
        for j in range(c):
            base = start if i == 0 and j == 0 else max(m[i - 1][j] if i else -LIM, m[i][j - 1] if j else -LIM)
            m[i][j] = min(LIM, base + rng.randint(0, d))
    return m


def pick_target(rng, m):
    flat = [x for row in m for x in row]
    k = rng.random()
    if k < 0.45:
        return rng.choice(flat)
    if k < 0.55:
        return rng.choice([m[0][0], m[-1][-1], m[0][-1], m[-1][0]])
    have = set(flat)
    cand = [x + 1 for x in flat if x < LIM and x + 1 not in have] + [x - 1 for x in flat if x > -LIM and x - 1 not in have]
    return rng.choice(cand) if cand else rng.randint(-LIM, LIM)


def generate(rng, h):
    ex = [[1, 4, 7, 11, 15], [2, 5, 8, 12, 19], [3, 6, 9, 16, 22], [10, 13, 14, 17, 24], [18, 21, 23, 26, 30]]
    tests = [h.case(ex, 5), h.case(ex, 20), h.case(ex, 1), h.case(ex, 30), h.case(ex, 0), h.case(ex, 31), h.case(ex, 18),
             h.case(ex, 15), h.case([[7]], 7), h.case([[7]], -7), h.case([[-LIM, LIM]], LIM), h.case([[-LIM], [LIM]], 0),
             h.case([[3, 3, 3], [3, 3, 3]], 3), h.case([[3, 3, 3], [3, 3, 3]], 4), h.case([[1, 2, 3, 4, 5, 6]], 7),
             h.case([[1], [2], [3], [4], [5], [6]], 6)]
    for _ in range(30):
        r, c = rng.randint(1, 7), rng.randint(1, 7)
        m = young(rng, r, c, rng.randint(-50, 50), rng.choice([1, 3, 10]))
        tests.append(h.case(m, pick_target(rng, m)))
    for _ in range(12):
        r, c = rng.randint(1, 60), rng.randint(1, 60)
        m = young(rng, r, c, rng.randint(-LIM, 0), rng.choice([2, 100, 10**6]))
        tests.append(h.case(m, pick_target(rng, m)))
    m = young(rng, 200, 200, -LIM, 2 * LIM // 400)
    tests.append(h.stress(h.case(m, m[199][0])))
    tests.append(h.stress(h.case(m, m[0][199] + 1 if m[0][199] + 1 != m[1][199] else m[0][199] - 1)))
    m = young(rng, 200, 200, -LIM, 4 * LIM // 400)
    tests.append(h.stress(h.case(m, m[199][199])))
    return tests
